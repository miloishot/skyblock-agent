package io.github.bogdanvelicu.kelpie.agent.movement;

import io.github.bogdanvelicu.kelpie.agent.knowledge.ToolStats;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pure tool selection from owned tools and verified lore/stats. Verified axes rank by estimated logs/sec; unknown
 * stats never win a ranking, but a recognized held axe may be returned explicitly as an unverified fallback, else stop.
 */
public final class ToolSelector {
    public record Selection(ToolStats tool, boolean verifiedStats, List<ToolStats> rankedVerified, String reason) {
        public Selection {
            rankedVerified = List.copyOf(rankedVerified);
        }
        public boolean hasTool() { return tool != null; }
    }

    private ToolSelector() {
    }

    public static Selection select(List<ToolStats> owned) {
        List<ToolStats> all = owned == null ? List.of() : owned;
        List<ToolStats> verified = new ArrayList<>();
        List<ToolStats> fallback = new ArrayList<>();
        for (ToolStats t : all) {
            if (t == null || !t.usable()) continue;
            if (t.statsKnown() && t.estimatedLogsPerSecond() > 0) verified.add(t);
            else fallback.add(t);
        }
        verified.sort(Comparator.comparingDouble(ToolStats::estimatedLogsPerSecond).reversed()
                .thenComparing(ToolStats::itemName).thenComparingInt(ToolStats::slot));
        if (!verified.isEmpty()) {
            return new Selection(verified.get(0), true, verified, "best_verified_logs_per_second");
        }
        if (!fallback.isEmpty()) {
            return new Selection(fallback.get(0), false, List.of(), "fallback_known_axe_unverified_stats");
        }
        return new Selection(null, false, List.of(), "no_usable_axe_stop");
    }
}
