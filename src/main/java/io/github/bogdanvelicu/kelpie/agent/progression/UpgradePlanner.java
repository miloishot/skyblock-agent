package io.github.bogdanvelicu.kelpie.agent.progression;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Pure upgrade decision planner. It never trades or buys: it ranks candidate upgrades and returns an explainable
 * outcome. Observed purse, quote freshness and Balanced caps are always applied; reserve is never spent.
 */
public final class UpgradePlanner {
    public enum Outcome { BUY_NOW, SAVE, FARM_ITEMS, FARM_COLLECTION, TRAIN_SKILL, STEPPING_STONE, DEFER }

    public record Caps(double maxPurchaseFractionOfPurse, double maxDailyDeploymentFraction, double reserveFraction,
                       long maxPriceAgeMs) {
        public Caps {
            checkFraction(maxPurchaseFractionOfPurse, "maxPurchaseFractionOfPurse");
            checkFraction(maxDailyDeploymentFraction, "maxDailyDeploymentFraction");
            checkFraction(reserveFraction, "reserveFraction");
            if (maxPurchaseFractionOfPurse > maxDailyDeploymentFraction) throw new IllegalArgumentException("purchase cap exceeds daily cap");
            if (maxPriceAgeMs <= 0) throw new IllegalArgumentException("maxPriceAgeMs must be > 0");
        }
        private static void checkFraction(double v, String name) {
            if (!Double.isFinite(v) || v < 0 || v > 1) throw new IllegalArgumentException(name + " must be in [0,1]");
        }
        public static Caps balanced() {
            return new Caps(0.25, 0.50, 0.20, 30 * 60 * 1000L);
        }
    }

    private UpgradePlanner() {
    }

    /** Amount that can be spent on one new purchase now without breaching reserve, per-purchase or daily cap. */
    public static double allowedNow(ProgressState state, Caps caps) {
        double purse = state.purse();
        double aboveReserve = Math.max(0, purse - purse * caps.reserveFraction());
        double perPurchase = purse * caps.maxPurchaseFractionOfPurse();
        double dailyRemaining = Math.max(0, purse * caps.maxDailyDeploymentFraction() - state.deployedTodayUsd());
        return Math.min(aboveReserve, Math.min(perPurchase, dailyRemaining));
    }

    public static List<AcquisitionPlan> plan(ProgressState state, List<UpgradeCandidate> candidates, Caps caps, long nowMs) {
        if (state == null || candidates == null || caps == null) throw new IllegalArgumentException("state/candidates/caps required");
        List<AcquisitionPlan> out = new ArrayList<>();
        for (UpgradeCandidate c : candidates) {
            out.add(decide(state, c, caps, nowMs));
        }
        // Deferred/vetoed proposals are kept for audit but never outrank an actionable plan.
        out.sort(Comparator.comparingInt((AcquisitionPlan p) -> p.outcome() == Outcome.DEFER ? 1 : 0)
                .thenComparing(Comparator.comparingDouble(AcquisitionPlan::score).reversed())
                .thenComparing(AcquisitionPlan::candidateId));
        return List.copyOf(out);
    }

    private static AcquisitionPlan decide(ProgressState state, UpgradeCandidate c, Caps caps, long nowMs) {
        double allowed = allowedNow(state, caps);
        GapAnalyzer.Gaps gaps = GapAnalyzer.analyze(state, c);
        ProgressState.PriceQuote quote = state.prices().get(c.id());
        double price = quote == null ? 0 : quote.coins();
        double score = c.benefit() * c.priority() / (1.0 + Math.sqrt(Math.max(0, price)));
        CollectionPlan cp = null;
        String reason;
        Outcome outcome;
        float confidence = 1f;

        if (state.vetoed().contains(c.id())) {
            outcome = Outcome.DEFER; reason = "user_veto";
        } else if (gaps.hasUnknown()) {
            outcome = Outcome.DEFER; reason = "unknown_requirement"; confidence = 0f;
        } else if (!gaps.unlock().isEmpty()) {
            outcome = Outcome.DEFER; reason = "prerequisite_unmet:" + gaps.unlock().get(0).target();
        } else if (!gaps.location().isEmpty()) {
            outcome = Outcome.DEFER; reason = "location_unavailable:" + gaps.location().get(0).target();
        } else if (quote == null) {
            outcome = Outcome.DEFER; reason = "missing_price"; confidence = 0f;
        } else if (quote.observedAtMs() > nowMs || nowMs - quote.observedAtMs() > caps.maxPriceAgeMs()) {
            outcome = Outcome.DEFER; reason = "stale_price"; confidence = 0f;
        } else if (!gaps.collection().isEmpty()) {
            outcome = Outcome.FARM_COLLECTION;
            Requirement first = gaps.collection().get(0);
            cp = CollectionPlan.from(c.id(), state, first);
            reason = "collection_tier_deficit:" + first.target() + " " + cp.currentTier() + "/" + cp.requiredTier();
        } else if (!gaps.skill().isEmpty()) {
            Requirement first = gaps.skill().get(0);
            outcome = Outcome.TRAIN_SKILL;
            reason = "skill_level_deficit:" + first.target() + " " + (int) first.current(state) + "/" + (int) Math.ceil(first.required());
        } else if (!gaps.material().isEmpty()) {
            Requirement first = gaps.material().get(0);
            outcome = Outcome.FARM_ITEMS;
            reason = "material_deficit:" + first.target() + " need " + first.deficit(state);
        } else if (price <= allowed + 1e-9) {
            if (c.isSteppingStone()) {
                outcome = Outcome.STEPPING_STONE;
                reason = "affordable_intermediate_for:" + c.steppingStoneFor();
            } else {
                outcome = Outcome.BUY_NOW;
                reason = "within_reserve_purchase_and_daily_caps";
            }
        } else {
            outcome = Outcome.SAVE;
            double reserve = state.purse() * caps.reserveFraction();
            if (price > state.purse() - reserve) reason = "save_to_preserve_reserve";
            else if (price > state.purse() * caps.maxPurchaseFractionOfPurse()) reason = "per_purchase_cap";
            else reason = "daily_deployment_cap";
        }
        double shortfall = outcome == Outcome.SAVE ? Math.max(0, price - allowed) : 0;
        return new AcquisitionPlan(c.id(), outcome, reason, gaps.unmet(), price, allowed, shortfall, score, confidence, cp);
    }
}
