package io.github.bogdanvelicu.kelpie.agent.movement;

import io.github.bogdanvelicu.kelpie.agent.knowledge.ToolStats;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ToolSelectorTest {
    private static ToolStats tool(int slot, String name, String id, boolean known, double base, double eff, double haste,
                                  boolean sweep, boolean throwing, int durability) {
        return new ToolStats(slot, name, id, true, known, base, eff, haste, sweep, throwing, "None", durability);
    }

    @Test
    void verifiedAxesRankByLogsPerSecondOnlyAndUnknownNeverOutranksVerified() {
        ToolStats slow = tool(0, "Basic Axe", "basic", true, 2, 1.0, 1.0, false, false, 100);
        ToolStats fast = tool(1, "World Eater", "arbitrary_id", true, 3, 1.4, 1.2, true, false, 100);
        ToolStats unknown = tool(2, "Toil Treecapitator", "unknown_lore", false, 999, 9, 9, true, true, 100);
        ToolSelector.Selection s = ToolSelector.select(List.of(unknown, slow, fast));
        assertEquals(fast, s.tool());
        assertTrue(s.verifiedStats());
        assertEquals("best_verified_logs_per_second", s.reason());
        assertEquals(List.of(fast, slow), s.rankedVerified());
        assertTrue(fast.estimatedLogsPerSecond() > slow.estimatedLogsPerSecond());
        assertEquals(0, unknown.estimatedLogsPerSecond(), "unknown stats must not be scored");
        assertEquals(slow, ToolSelector.select(List.of(slow)).tool());
    }

    @Test
    void unknownStatsReturnExplicitFallbackOrStopAndBrokenToolsIgnored() {
        ToolStats unknown = tool(0, "Toil Treecapitator", "maybe_treecap", false, 0, 1, 1, false, false, 50);
        ToolSelector.Selection fallback = ToolSelector.select(List.of(unknown));
        assertFalse(fallback.verifiedStats());
        assertEquals(unknown, fallback.tool());
        assertEquals("fallback_known_axe_unverified_stats", fallback.reason());
        assertTrue(fallback.rankedVerified().isEmpty());
        ToolStats broken = new ToolStats(0, "Axe", "x", true, true, 5, 1, 1, false, false, "", 0);
        ToolSelector.Selection none = ToolSelector.select(List.of(broken, unknown));
        assertEquals(unknown, none.tool(), "broken verified tool ignored; usable unknown fallback remains");
        ToolSelector.Selection stop = ToolSelector.select(List.of(broken));
        assertFalse(stop.hasTool());
        assertEquals("no_usable_axe_stop", stop.reason());
        assertFalse(ToolSelector.select(List.of()).hasTool());
    }
}
