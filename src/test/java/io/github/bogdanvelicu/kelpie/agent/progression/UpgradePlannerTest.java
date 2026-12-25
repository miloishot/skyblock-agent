package io.github.bogdanvelicu.kelpie.agent.progression;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpgradePlannerTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final UpgradePlanner.Caps CAPS = UpgradePlanner.Caps.balanced();

    private static ProgressState.PriceQuote quote(double coins, long at) {
        return new ProgressState.PriceQuote(coins, at, "fixture");
    }

    private static ProgressState state(double purse, Map<String, Double> items, Map<String, Integer> collections,
                                       Map<String, Integer> skills, Set<String> unlocked, Set<String> locations,
                                       Map<String, ProgressState.PriceQuote> prices, Set<String> vetoed, double deployed) {
        return new ProgressState(purse, items, collections, skills, unlocked, locations, prices, vetoed, deployed);
    }

    private static UpgradeCandidate candidate(String id, double benefit, double priority, List<Requirement> reqs,
                                              String steppingFor) {
        return new UpgradeCandidate(id, id + " name", benefit, priority, reqs, steppingFor);
    }

    private static UpgradeCandidate simple(String id) {
        return candidate(id, 1, 1, List.of(), "");
    }

    private static AcquisitionPlan one(ProgressState s, UpgradeCandidate c, long now) {
        return UpgradePlanner.plan(s, List.of(c), CAPS, now).get(0);
    }

    @Test
    void affordableUpgradeWithinBalancedCapsIsBuyNowAndPreservesReserve() {
        ProgressState s = state(1000, Map.of(), Map.of(), Map.of(), Set.of(), Set.of(), Map.of("sword", quote(200, NOW)), Set.of(), 0);
        AcquisitionPlan p = one(s, simple("sword"), NOW);
        assertEquals(UpgradePlanner.Outcome.BUY_NOW, p.outcome());
        assertEquals("within_reserve_purchase_and_daily_caps", p.reason());
        assertEquals(200, p.quotedCoins());
        assertEquals(250, p.allowedNow(), 0.0001);
        assertEquals(0, p.coinShortfall());
        assertEquals(1f, p.confidence());
        assertTrue(p.unmet().isEmpty());
        double after = 1000 - p.quotedCoins();
        assertTrue(after >= 1000 * CAPS.reserveFraction());
        assertTrue(p.quotedCoins() <= 1000 * CAPS.maxPurchaseFractionOfPurse());
        assertTrue(s.deployedTodayUsd() + p.quotedCoins() <= 1000 * CAPS.maxDailyDeploymentFraction());
    }

    @Test
    void missingArtifactCollectionProducesSpecificCollectionPlan() {
        ProgressState s = state(1000, Map.of(), Map.of("WHEAT", 3), Map.of(), Set.of(), Set.of(), Map.of("artifact", quote(200, NOW)), Set.of(), 0);
        UpgradeCandidate c = candidate("artifact", 2, 1, List.of(Requirement.collection("WHEAT", 5)), "");
        AcquisitionPlan p = one(s, c, NOW);
        assertEquals(UpgradePlanner.Outcome.FARM_COLLECTION, p.outcome());
        assertEquals("collection_tier_deficit:WHEAT 3/5", p.reason());
        assertEquals(1, p.unmet().size());
        assertEquals(new CollectionPlan("artifact", "WHEAT", 3, 5, 2), p.collectionPlan());
        assertEquals(2, p.collectionPlan().deficit());
    }

    @Test
    void materialSkillUnlockLocationAndUnknownRequirementsAreDifferentiated() {
        Map<String, ProgressState.PriceQuote> price = Map.of("x", quote(200, NOW));
        ProgressState base = state(1000, Map.of("wheat", 32.0), Map.of(), Map.of("FARMING", 7), Set.of(), Set.of(), price, Set.of(), 0);
        AcquisitionPlan mat = one(base, candidate("x", 1, 1, List.of(Requirement.material("wheat", 64)), ""), NOW);
        assertEquals(UpgradePlanner.Outcome.FARM_ITEMS, mat.outcome());
        assertTrue(mat.reason().contains("material_deficit:wheat need 32.0"));
        assertEquals(32, mat.unmet().get(0).deficit(base));
        AcquisitionPlan skill = one(base, candidate("x", 1, 1, List.of(Requirement.skill("FARMING", 10)), ""), NOW);
        assertEquals(UpgradePlanner.Outcome.TRAIN_SKILL, skill.outcome());
        assertEquals("skill_level_deficit:FARMING 7/10", skill.reason());
        AcquisitionPlan unlock = one(base, candidate("x", 1, 1, List.of(Requirement.unlock("garden")), ""), NOW);
        assertEquals(UpgradePlanner.Outcome.DEFER, unlock.outcome());
        assertEquals("prerequisite_unmet:garden", unlock.reason());
        AcquisitionPlan location = one(base, candidate("x", 1, 1, List.of(Requirement.location("garden")), ""), NOW);
        assertEquals(UpgradePlanner.Outcome.DEFER, location.outcome());
        assertEquals("location_unavailable:garden", location.reason());
        AcquisitionPlan unknown = one(base, candidate("x", 1, 1, List.of(Requirement.unknown("missing catalog")), ""), NOW);
        assertEquals(UpgradePlanner.Outcome.DEFER, unknown.outcome());
        assertEquals("unknown_requirement", unknown.reason());
        assertEquals(0f, unknown.confidence());
    }

    @Test
    void expensiveUpgradeIsSaveForPerPurchaseReserveOrDailyCapReason() {
        ProgressState pricey = state(1000, Map.of(), Map.of(), Map.of(), Set.of(), Set.of(), Map.of("x", quote(400, NOW)), Set.of(), 0);
        AcquisitionPlan perPurchase = one(pricey, simple("x"), NOW);
        assertEquals(UpgradePlanner.Outcome.SAVE, perPurchase.outcome());
        assertEquals("per_purchase_cap", perPurchase.reason());
        assertEquals(150, perPurchase.coinShortfall(), 0.0001);
        assertEquals(250, perPurchase.allowedNow(), 0.0001);

        ProgressState lowPurse = state(300, Map.of(), Map.of(), Map.of(), Set.of(), Set.of(), Map.of("x", quote(280, NOW)), Set.of(), 0);
        AcquisitionPlan reserve = one(lowPurse, simple("x"), NOW);
        assertEquals(UpgradePlanner.Outcome.SAVE, reserve.outcome());
        assertEquals("save_to_preserve_reserve", reserve.reason());
        assertEquals(75, reserve.allowedNow(), 0.0001);
        assertTrue(280 > 300 - 300 * CAPS.reserveFraction(), "must not breach 20% reserve");

        ProgressState daily = state(1000, Map.of(), Map.of(), Map.of(), Set.of(), Set.of(), Map.of("x", quote(220, NOW)), Set.of(), 300);
        AcquisitionPlan dailyPlan = one(daily, simple("x"), NOW);
        assertEquals(UpgradePlanner.Outcome.SAVE, dailyPlan.outcome());
        assertEquals("daily_deployment_cap", dailyPlan.reason());
        assertEquals(200, dailyPlan.allowedNow(), 0.0001);
    }

    @Test
    void steppingStoneIsFlaggedSeparatelyAndPriceMustBeFresh() {
        ProgressState s = state(1000, Map.of(), Map.of(), Map.of(), Set.of(), Set.of(), Map.of("step", quote(200, NOW)), Set.of(), 0);
        UpgradeCandidate step = candidate("step", 1, 1, List.of(), "endgame_sword");
        AcquisitionPlan p = one(s, step, NOW);
        assertEquals(UpgradePlanner.Outcome.STEPPING_STONE, p.outcome());
        assertEquals("affordable_intermediate_for:endgame_sword", p.reason());
        ProgressState missing = state(1000, Map.of(), Map.of(), Map.of(), Set.of(), Set.of(), Map.of(), Set.of(), 0);
        AcquisitionPlan m = one(missing, step, NOW);
        assertEquals(UpgradePlanner.Outcome.DEFER, m.outcome());
        assertEquals("missing_price", m.reason());
        assertEquals(0f, m.confidence());
        ProgressState stale = state(1000, Map.of(), Map.of(), Map.of(), Set.of(), Set.of(),
                Map.of("step", quote(200, NOW - CAPS.maxPriceAgeMs() - 1)), Set.of(), 0);
        AcquisitionPlan old = one(stale, step, NOW);
        assertEquals(UpgradePlanner.Outcome.DEFER, old.outcome());
        assertEquals("stale_price", old.reason());
        ProgressState future = state(1000, Map.of(), Map.of(), Map.of(), Set.of(), Set.of(),
                Map.of("step", quote(200, NOW + 1)), Set.of(), 0);
        assertEquals("stale_price", one(future, step, NOW).reason());
    }

    @Test
    void vetoWinsAndUserPriorityChangesRankingButNeverCaps() {
        Map<String, ProgressState.PriceQuote> prices = Map.of("a", quote(200, NOW), "b", quote(200, NOW), "veto", quote(1, NOW));
        ProgressState s = state(1000, Map.of(), Map.of(), Map.of(), Set.of(), Set.of(), prices, Set.of("veto"), 0);
        UpgradeCandidate low = candidate("a", 1, 1, List.of(), "");
        UpgradeCandidate high = candidate("b", 1, 3, List.of(), "");
        UpgradeCandidate veto = candidate("veto", 100, 100, List.of(), "");
        List<AcquisitionPlan> plans = UpgradePlanner.plan(s, List.of(low, veto, high), CAPS, NOW);
        assertEquals("b", plans.get(0).candidateId());
        assertTrue(plans.get(0).score() > plans.get(1).score());
        AcquisitionPlan v = plans.stream().filter(p -> p.candidateId().equals("veto")).findFirst().orElseThrow();
        assertEquals(UpgradePlanner.Outcome.DEFER, v.outcome());
        assertEquals("user_veto", v.reason());
    }

    @Test
    void allSevenOutcomesAreRepresentedInOnePlannerPass() {
        Map<String, ProgressState.PriceQuote> prices = new LinkedHashMap<>();
        for (String id : List.of("buy", "save", "items", "collection", "skill", "step", "defer")) {
            prices.put(id, quote(id.equals("save") ? 400 : 200, NOW));
        }
        ProgressState s = state(1000, Map.of("wheat", 2.0), Map.of("WHEAT", 1), Map.of("FARMING", 1), Set.of(), Set.of(), prices, Set.of(), 0);
        List<UpgradeCandidate> cs = new ArrayList<>();
        cs.add(simple("buy"));
        cs.add(simple("save"));
        cs.add(candidate("items", 1, 1, List.of(Requirement.material("wheat", 64)), ""));
        cs.add(candidate("collection", 1, 1, List.of(Requirement.collection("WHEAT", 5)), ""));
        cs.add(candidate("skill", 1, 1, List.of(Requirement.skill("FARMING", 10)), ""));
        cs.add(candidate("step", 1, 1, List.of(), "buy"));
        cs.add(candidate("defer", 1, 1, List.of(Requirement.unlock("garden")), ""));
        EnumSet<UpgradePlanner.Outcome> outcomes = EnumSet.noneOf(UpgradePlanner.Outcome.class);
        for (AcquisitionPlan p : UpgradePlanner.plan(s, cs, CAPS, NOW)) {
            outcomes.add(p.outcome());
            assertTrue(p.outcome() == UpgradePlanner.Outcome.BUY_NOW || p.outcome() == UpgradePlanner.Outcome.STEPPING_STONE
                    || p.quotedCoins() == 0 || p.allowedNow() <= 250.0001);
            assertFalse(p.outcome() == UpgradePlanner.Outcome.BUY_NOW && p.quotedCoins() > p.allowedNow());
            assertFalse(p.outcome() == UpgradePlanner.Outcome.BUY_NOW && s.purse() - p.quotedCoins() < s.purse() * CAPS.reserveFraction());
        }
        assertEquals(EnumSet.allOf(UpgradePlanner.Outcome.class), outcomes);
    }
}
