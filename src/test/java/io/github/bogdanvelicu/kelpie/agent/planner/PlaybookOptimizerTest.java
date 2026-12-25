package io.github.bogdanvelicu.kelpie.agent.planner;

import io.github.bogdanvelicu.kelpie.agent.memory.Playbook;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlaybookOptimizerTest {
    private static Playbook base() {
        return new Playbook(1, "park_oak", "forage trees", "gather_tree_resource", "tree_log:OAK", "hypixel", "Park", "Park",
                101L, "profile1", "tool1", "area", List.of("tree:a"), 42, 96, 12, 10, 5, 100, 1,
                List.of("stop on unsafe"), Map.of("variant", "default"), "2026-12-25T12:00:00Z");
    }

    private static PlaybookOptimizer.Run run(String variant, double yield, double xp, double seconds, int stops,
                                             boolean safety, boolean complete) {
        return new PlaybookOptimizer.Run(variant, yield, xp, seconds, stops, 30, 60, 10, safety, complete,
                List.of("tree:b", "tree:c"), Map.of("variant", variant));
    }

    @Test
    void verifiedBetterRunBecomesBestAndKeepsParametersNotInputPlayback() {
        Playbook base = base();
        PlaybookOptimizer.Run better = run("dense-first", 15, 8, 90, 1, false, true);
        PlaybookOptimizer.Decision d = PlaybookOptimizer.optimize(base, List.of(better));
        assertTrue(d.improved());
        assertFalse(d.safetyOverride());
        assertEquals("best_verified_local_run:dense-first", d.reason());
        assertEquals(base.id(), d.best().id());
        assertEquals(15, d.best().yieldPerMinute());
        assertEquals(8, d.best().xpPerMinute());
        assertEquals(90, d.best().completionTimeSeconds());
        assertEquals(2, d.best().runs());
        assertEquals("dense-first", d.best().parameters().get("variant"));
        assertEquals(List.of("tree:b", "tree:c"), d.best().routeSummary());
        assertEquals("tool1", d.best().toolFingerprint());
        assertEquals("short-hop", d.nextAlternative());
        Map<String, Object> journal = PlaybookOptimizer.journalSummary(base, d);
        assertEquals(true, journal.get("improved"));
        assertEquals(10.0, journal.get("yieldPerMinuteBefore"));
        assertEquals(15.0, journal.get("yieldPerMinuteAfter"));
        assertEquals("dense-first", d.best().parameters().get("variant"));
    }

    @Test
    void worseOrEqualLocalRunsKeepBaselineAndReplayIsDeterministic() {
        Playbook base = base();
        List<PlaybookOptimizer.Run> runs = List.of(run("default", 9, 4, 110, 3, false, true),
                run("short-hop", 10, 5, 100, 0, false, true));
        PlaybookOptimizer.Decision a = PlaybookOptimizer.optimize(base, runs);
        PlaybookOptimizer.Decision b = PlaybookOptimizer.optimize(base, runs);
        assertEquals(a, b);
        assertFalse(a.improved());
        assertEquals(base, a.best());
        assertEquals("kept_baseline_no_verified_improvement", a.reason());
        assertEquals("dense-first", a.nextAlternative());
    }

    @Test
    void safetyStopAlwaysOverridesHighYieldAndIncompleteRunsCannotImprove() {
        Playbook base = base();
        PlaybookOptimizer.Decision safetyOnly = PlaybookOptimizer.optimize(base, List.of(run("risky", 999, 999, 1, 0, true, true)));
        assertFalse(safetyOnly.improved());
        assertEquals(base, safetyOnly.best());
        assertTrue(safetyOnly.safetyOverride());
        assertEquals("safety_stop_overrides_optimization", safetyOnly.reason());
        assertTrue(safetyOnly.rejectedVariants().contains("risky"));
        PlaybookOptimizer.Decision mixed = PlaybookOptimizer.optimize(base, List.of(run("risky", 999, 999, 1, 0, true, true),
                run("normal", 11, 5, 100, 0, false, true)));
        assertTrue(mixed.improved());
        assertTrue(mixed.safetyOverride());
        assertEquals(11, mixed.best().yieldPerMinute());
        assertTrue(mixed.rejectedVariants().contains("risky"));
        assertFalse(mixed.best().yieldPerMinute() > 100);
        PlaybookOptimizer.Decision incomplete = PlaybookOptimizer.optimize(base, List.of(run("partial", 999, 999, 1, 0, false, false)));
        assertFalse(incomplete.improved());
        assertEquals(base, incomplete.best());
        assertEquals("no_verified_complete_run", incomplete.reason());
    }

    @Test
    void repeatedUnderperformanceSuggestsDiscardAndAlternativesAreBounded() {
        Playbook base = base();
        List<PlaybookOptimizer.Run> bad = List.of(run("v1", 2, 1, 300, 5, false, true),
                run("v2", 1, 1, 300, 5, false, true), run("v3", 3, 1, 300, 5, false, true));
        assertFalse(PlaybookOptimizer.recommendDiscard(base, bad, 4));
        assertTrue(PlaybookOptimizer.recommendDiscard(base, bad, 3));
        assertFalse(PlaybookOptimizer.recommendDiscard(base, List.of(bad.get(0), run("good", 20, 5, 80, 0, false, true)), 1));
        assertEquals("dense-first", PlaybookOptimizer.nextAlternative(base, Set.of()));
        assertEquals("short-hop", PlaybookOptimizer.nextAlternative(base, Set.of("dense-first")));
        assertNull(PlaybookOptimizer.nextAlternative(base, Set.of("dense-first", "short-hop", "nearby-sparse")));
    }
}
