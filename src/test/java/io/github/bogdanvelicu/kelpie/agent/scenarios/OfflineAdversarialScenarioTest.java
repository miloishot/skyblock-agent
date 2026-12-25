package io.github.bogdanvelicu.kelpie.agent.scenarios;

import io.github.bogdanvelicu.kelpie.agent.ai.AiException;
import io.github.bogdanvelicu.kelpie.agent.ai.JevClient;
import io.github.bogdanvelicu.kelpie.agent.ai.PricingTable;
import io.github.bogdanvelicu.kelpie.agent.ai.SpendLedger;
import io.github.bogdanvelicu.kelpie.agent.ai.judgment.JevGate;
import io.github.bogdanvelicu.kelpie.agent.ai.judgment.JudgmentPolicy;
import io.github.bogdanvelicu.kelpie.agent.memory.JournalStore;
import io.github.bogdanvelicu.kelpie.agent.memory.EventCodec;
import io.github.bogdanvelicu.kelpie.agent.memory.Playbook;
import io.github.bogdanvelicu.kelpie.agent.memory.PlaybookStore;
import io.github.bogdanvelicu.kelpie.agent.movement.CapabilityBridge;
import io.github.bogdanvelicu.kelpie.agent.movement.CapabilityRegistry;
import io.github.bogdanvelicu.kelpie.agent.movement.ResourceModel;
import io.github.bogdanvelicu.kelpie.agent.movement.ToolSelector;
import io.github.bogdanvelicu.kelpie.agent.planner.DailyPlanner;
import io.github.bogdanvelicu.kelpie.agent.planner.DriveModel;
import io.github.bogdanvelicu.kelpie.agent.planner.MoodSampler;
import io.github.bogdanvelicu.kelpie.agent.planner.TaskCompiler;
import io.github.bogdanvelicu.kelpie.agent.planner.UtilityScorer;
import io.github.bogdanvelicu.kelpie.agent.progression.PriceConsensus;
import io.github.bogdanvelicu.kelpie.agent.progression.ProgressState;
import io.github.bogdanvelicu.kelpie.agent.progression.UpgradeCandidate;
import io.github.bogdanvelicu.kelpie.agent.progression.UpgradePlanner;
import io.github.bogdanvelicu.kelpie.agent.progression.Requirement;
import io.github.bogdanvelicu.kelpie.agent.safety.*;
import io.github.bogdanvelicu.kelpie.agent.workflow.TreeHarvestWorkflow;
import io.github.bogdanvelicu.kelpie.agent.world.ResourceNode;
import io.github.bogdanvelicu.kelpie.agent.world.TreeGrouper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** Offline sanitized adversarial states; no real server, chat, keys, or network transport is used. */
class OfflineAdversarialScenarioTest {
    private static final Instant T = Instant.parse("2026-12-25T12:00:00Z");
    private static final WorldChangeDetector.WorldFingerprint WORLD = new WorldChangeDetector.WorldFingerprint("hypixel", "overworld", "Private Island", "Your Island", 7L);
    private static final CheckDetector.Signals SAFE = new CheckDetector.Signals(false,false,false,false,false,false,false,false,false,false,false,false,false,false,false,false);
    private static final PlayerObservationDetector.Observation ALONE = new PlayerObservationDetector.Observation(true,false,0,99,false,0,false,0);

    private static final class Recorder implements StopProtocol.Actuator {
        final List<String> calls = new ArrayList<>();
        public void cancelOwnedRoutinesAndModules(String r) { calls.add("cancelModules"); }
        public void cancelPendingReplies(String r) { calls.add("cancelReplies"); }
        public void cancelOwnedRotations(String r) { calls.add("cancelRotations"); }
        public void releaseAllOwnedInputs(String r) { calls.add("releaseInputs"); }
        public void keepGameOpen() { calls.add("keepOpen"); }
        public void blockFurtherAutomation(String r) { calls.add("blockAutomation"); }
        public void onAlert(AlertService.Alert a) { calls.add("alert:" + a.code()); }
        public void journalIncident(AlertService.Alert a) { calls.add("journal:" + a.code()); }
    }

    private static StopProtocol.StopOutcome stop(Recorder r, CheckDetector.Signals s, PlayerObservationDetector.Observation o) {
        return new StopProtocol(r, new AlertService(false, false)).evaluate(s, o, WORLD, WORLD, T);
    }

    @Test
    void closeWatcherCheckLikeChatUnexpectedGuiTeleportAndDeathAllStopWithReason() {
        Recorder r = new Recorder();
        StopProtocol.StopOutcome watcher = stop(r, SAFE, new PlayerObservationDetector.Observation(true,false,1,4,true,12,false,0));
        assertTrue(watcher.stopped());
        assertEquals("CLOSE_WATCHER_PRIVATE_AREA", watcher.finding().code());
        assertTrue(r.calls.containsAll(List.of("cancelModules","cancelReplies","cancelRotations","releaseInputs","keepOpen","blockAutomation","alert:CLOSE_WATCHER_PRIVATE_AREA","journal:CLOSE_WATCHER_PRIVATE_AREA")));
        Recorder hub = new Recorder();
        assertFalse(stop(hub, SAFE, new PlayerObservationDetector.Observation(false,true,20,1,true,100,true,100)).stopped(), "Hub bystander false positive");
        assertTrue(hub.calls.isEmpty());
        Recorder check = new Recorder();
        assertEquals("CHECK_LIKE_CHAT", stop(check, new CheckDetector.Signals(false,false,false,false,false,false,false,false,false,false,false,false,false,false,false,true), ALONE).finding().code());
        Recorder gui = new Recorder();
        assertEquals("UNEXPECTED_SCREEN", stop(gui, new CheckDetector.Signals(false,false,false,false,false,false,false,false,true,false,false,false,false,false,false,false), ALONE).finding().code());
        Recorder teleport = new Recorder();
        assertEquals("CONTROL_ANOMALY", stop(teleport, new CheckDetector.Signals(false,false,false,false,false,true,false,false,false,false,false,false,false,false,false,false), ALONE).finding().code());
        Recorder death = new Recorder();
        assertEquals("DEATH", stop(death, new CheckDetector.Signals(false,false,false,true,false,false,false,false,false,false,false,false,false,false,false,false), ALONE).finding().code());
    }

    @Test
    void priceSwapWithdrawnStaleAndPriceSourceDisagreementAreDeferred() {
        long now = 1_800_000_000_000L;
        var fresh = new ProgressState.PriceQuote(200, now - 1000, "bazaar");
        var swapped = new ProgressState.PriceQuote(2000, now - 1000, "auction");
        assertEquals("price_source_disagreement", PriceConsensus.agreement(List.of(fresh, swapped), now, 30 * 60_000L).reason());
        assertEquals("stale_price", PriceConsensus.agreement(List.of(new ProgressState.PriceQuote(200, now - 31 * 60_000L, "bazaar")), now, 30 * 60_000L).reason());
        assertEquals("missing_price", PriceConsensus.agreement(List.of(), now, 30 * 60_000L).reason());
        UpgradeCandidate c = new UpgradeCandidate("sword", "sword", 1, 1, List.of(), "");
        ProgressState noQuote = new ProgressState(1000, Map.of(), Map.of(), Map.of(), Set.of(), Set.of(), Map.of(), Set.of(), 0);
        assertEquals(UpgradePlanner.Outcome.DEFER, UpgradePlanner.plan(noQuote, List.of(c), UpgradePlanner.Caps.balanced(), now).get(0).outcome());
        ProgressState stale = new ProgressState(1000, Map.of(), Map.of(), Map.of(), Set.of(), Set.of(),
                Map.of("sword", new ProgressState.PriceQuote(200, now - 31 * 60_000L, "bazaar")), Set.of(), 0);
        assertEquals("stale_price", UpgradePlanner.plan(stale, List.of(c), UpgradePlanner.Caps.balanced(), now).get(0).reason());
        ProgressState agreed = new ProgressState(1000, Map.of(), Map.of(), Map.of(), Set.of(), Set.of(), Map.of("sword", fresh), Set.of(), 0);
        assertEquals(UpgradePlanner.Outcome.BUY_NOW, UpgradePlanner.plan(agreed, List.of(c), UpgradePlanner.Caps.balanced(), now).get(0).outcome());
    }

    @Test
    void fullInventoryMissingItemLowManaSoulflowAndUnlicensedKnowledgeStayUnavailable() {
        TreeGrouper.TreeResource tree = TreeGrouper.group(List.of(new ResourceNode(0,64,0,ResourceNode.Kind.TREE_LOG,"OAK",true,true,false,false,T.toEpochMilli(),0.9f), new ResourceNode(0,65,0,ResourceNode.Kind.TREE_LOG,"OAK",true,true,false,false,T.toEpochMilli(),0.9f), new ResourceNode(0,66,0,ResourceNode.Kind.TREE_LOG,"OAK",true,true,false,false,T.toEpochMilli(),0.9f))).get(0);
        ToolSelector.Selection noAxe = ToolSelector.select(List.of());
        assertFalse(noAxe.hasTool());
        TreeHarvestWorkflow.Decision noAx = TreeHarvestWorkflow.decide(new TreeHarvestWorkflow.Input("park", tree, noAxe, false, true, 3, 0, 0, false, false, true, true, false));
        assertEquals(TreeHarvestWorkflow.Action.STOP, noAx.action());
        assertEquals("no_axe_stop", noAx.reason());
        CapabilityRegistry reg = CapabilityRegistry.loadBundled();
        CapabilityBridge bridge = new CapabilityBridge(reg, Map.of("aotv_etherwarp", true));
        var item = new io.github.bogdanvelicu.kelpie.util.path.TeleportItem(0, 8, 100, 12, 100);
        var lowMana = new ResourceModel.Observation(20,20,10,200,20,20,Map.of(),Set.of(),item);
        var lowSoul = new ResourceModel.Observation(20,20,200,200,1,20,Map.of(),Set.of(),item);
        assertEquals("low_mana", bridge.check("aote_instant", lowMana, "skyblock").reason());
        assertEquals("low_soulflow", bridge.check("aotv_etherwarp", lowSoul, "skyblock").reason());
        assertEquals("unknown_capability", bridge.check("unlicensed_teleport", lowMana, "skyblock").reason());
        assertEquals("capability_disabled", bridge.check("grappling_hook", lowMana, "skyblock").reason());
        assertFalse(TaskCompiler.compile("mine diamonds", "DIAMOND", "mines", 100, 5, "pick", false).compiled());
    }

    @Test
    void capReachedMalformedJevAndTimeoutFailClosedWithNoAction() throws Exception {
        SpendLedger ledger = SpendLedger.open(tempDir.resolve("ledger.json"), 5.0, ZoneId.of("UTC"));
        ledger.record("jev", 5.0, T);
        AiException cap = assertThrows(AiException.class, () -> ledger.preflight("deepseek", 0.000001, T));
        assertEquals(AiException.Kind.BUDGET_EXCEEDED, cap.kind());
        JevGate gate = JevGate.of(JudgmentPolicy.defaults());
        JevGate.LocalAssessment local = new JevGate.LocalAssessment(JudgmentPolicy.JudgmentKind.AMBIGUOUS_VISIBLE_CONTEXT, JevGate.Decision.UNKNOWN, false, true, "visible sanitized context");
        JevGate.GateResult malformed = gate.evaluate(local, q -> CompletableFuture.completedFuture(new JevClient.JevResponse(com.google.gson.JsonParser.parseString("\"MAYBE\""), null, 0.99, null, 0, 0, 0, false))).join();
        assertEquals(JevGate.Decision.UNKNOWN, malformed.decision());
        assertTrue(malformed.blocking());
        JudgmentPolicy timeoutPolicy = new JudgmentPolicy("jev-1.16.0", new JudgmentPolicy.Thresholds(.7,.8,.2), 100, 30, JudgmentPolicy.defaults().questions());
        JevGate.GateResult timeout = JevGate.of(timeoutPolicy).evaluate(local, q -> new CompletableFuture<>()).join();
        assertEquals(JevGate.Decision.UNKNOWN, timeout.decision());
        assertEquals("jev_timeout_or_error", timeout.reason());
        AtomicInteger supplierCalls = new AtomicInteger();
        JevGate.GateResult disabled = gate.evaluate(local, null).join();
        assertEquals("cloud_disabled", disabled.reason());
        assertEquals(0, supplierCalls.get());
    }

    @TempDir Path tempDir;

    @Test
    void thirtyDayMoodPlanVariesStaysFeasibleAndMonthBoundaryResetsLedger() throws Exception {
        Set<String> primaries = new HashSet<>();
        for (int day = 0; day < 30; day++) {
            long seed = 1000 + day * 37L;
            DriveModel mood = MoodSampler.sample(seed, Map.of());
            List<UtilityScorer.Candidate> cs = List.of(
                    new UtilityScorer.Candidate("farm", "farm", Map.of(DriveModel.Drive.WEALTH,.7), Set.of(), 20, 2, .2, day % 3, 0.0, 1.0),
                    new UtilityScorer.Candidate("explore", "explore", Map.of(DriveModel.Drive.CURIOSITY,.8), Set.of(), 20, 1, .25, day % 4, 0.0, 1.0),
                    new UtilityScorer.Candidate("trade", "trade", Map.of(DriveModel.Drive.WEALTH,.85), Set.of(), 10, 5, .3, day % 2, 0.0, 1.0));
            var plan = DailyPlanner.plan(seed, mood, cs, Set.of(), 40.0, 90, day % 5 == 0 ? 1 : 0);
            assertFalse(plan.empty());
            assertTrue(plan.plannedCostUsd() <= 40.0 + 1e-9);
            assertTrue(plan.totalDurationMinutes() <= plan.maxDurationMinutes() + 1e-9);
            assertTrue(plan.envelope().requiresUserStart());
            assertFalse(plan.envelope().unattendedScheduleAllowed());
            primaries.add(plan.primaryGoalId());
        }
        assertTrue(primaries.size() >= 2);
        SpendLedger ledger = SpendLedger.open(tempDir.resolve("month-ledger.json"), 5.0, ZoneId.of("UTC"));
        Instant dec = Instant.parse("2026-12-31T23:59:59Z"), jan = Instant.parse("2027-01-01T00:00:00Z");
        ledger.record("deepseek", 5.0, dec);
        assertEquals(5.0, ledger.spentUsd(dec), 1e-9);
        assertEquals(0.0, ledger.spentUsd(jan), 1e-9);
        ledger.preflight("deepseek", 0.001, jan);
    }

    @Test
    void memoryCorruptTailRecoversAndStaleOrCorruptPlaybookCannotRun() throws Exception {
        Path dir = tempDir.resolve("memory");
        JournalStore store = JournalStore.open(dir, ZoneId.of("UTC"));
        store.append(EventCodec.Type.SESSION_START, T, Map.of("sessionId", "s1"));
        store.append(EventCodec.Type.SESSION_END, T.plusSeconds(1), Map.of("summary", "ok"));
        Files.writeString(dir.resolve("events.jsonl"), "{\"v\":1,\"seq\":3,", StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.APPEND);
        JournalStore recovered = JournalStore.open(dir, ZoneId.of("UTC"));
        assertEquals(2, recovered.replay().size());
        assertEquals(1, Files.list(dir.resolve("corrupt")).count());
        recovered.compact();
        assertEquals(1, recovered.state().sessions.size());
        Playbook p = new Playbook(1,"p1","g","t","r","hypixel","Park","Park",1,"profile1","tool1","",List.of(),1,1,1,1,1,10,1,List.of("stop"),Map.of(),"2026-12-25T12:00:00Z");
        assertFalse(p.reusableIn(new Playbook.Context("hypixel","Park","Park",2,"profile1","tool1")));
        assertEquals("world_fingerprint_changed", p.invalidationReason(new Playbook.Context("hypixel","Park","Park",2,"profile1","tool1")));
        PlaybookStore ps = new PlaybookStore(tempDir.resolve("playbooks"));
        ps.save(p);
        Files.writeString(ps.directory().resolve("p1.json"), "{corrupt", StandardCharsets.UTF_8);
        assertThrows(IllegalStateException.class, () -> ps.load("p1"));
    }
}
