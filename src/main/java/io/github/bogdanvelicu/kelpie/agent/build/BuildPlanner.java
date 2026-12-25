package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * General blueprint ordering/demand core for schematic, Garden-layout, bridge and wand/ruler-derived build jobs.
 * Pure planning only: real support faces/reach/rays are solved separately and every placement is verified before
 * the executor advances. Wand/ruler collection modes are deliberately not planned here.
 */
public final class BuildPlanner {
    public record Target(int x, int y, int z, String blockId, int layer) {
        public Target {
            if (blockId == null || blockId.isBlank() || layer < 0) throw new IllegalArgumentException("target requires blockId and nonnegative layer");
            if (y < -128 || y > 512) throw new IllegalArgumentException("target y out of range");
        }
    }
    public record Plan(boolean accepted, List<Target> orderedTargets, Map<String, Integer> requiredByBlock, String reason) {
        public Plan {
            orderedTargets = List.copyOf(orderedTargets);
            requiredByBlock = Map.copyOf(requiredByBlock);
        }
    }
    private BuildPlanner() { }
    public static Plan plan(List<Target> targets, int maxBlocks) {
        if (targets == null || targets.isEmpty()) return rejected("empty_build_plan");
        if (maxBlocks < 1 || maxBlocks > 4096) return rejected("invalid_max_blocks");
        if (targets.size() > maxBlocks) return rejected("build_plan_exceeds_limit");
        Set<String> occupied = new HashSet<>();
        Map<String,Integer> demand = new LinkedHashMap<>();
        for (Target t : targets) {
            if (t == null) return rejected("null_target");
            String key = t.x() + "," + t.y() + "," + t.z();
            if (!occupied.add(key)) return rejected("duplicate_target_position:" + key);
            demand.merge(t.blockId(), 1, Integer::sum);
        }
        List<Target> ordered = new ArrayList<>(targets);
        ordered.sort(Comparator.comparingInt(Target::layer).thenComparingInt(Target::y).thenComparingInt(Target::x).thenComparingInt(Target::z));
        return new Plan(true, ordered, demand, "validated_and_ordered_layers_bottom_up");
    }
    /** Compare a plan's required blocks with real available counts; missing quantities never go negative. */
    public static Map<String,Integer> missing(Plan plan, Map<String,Integer> available) {
        Map<String,Integer> result = new LinkedHashMap<>();
        if (plan == null || !plan.accepted()) return result;
        for (var entry : plan.requiredByBlock().entrySet()) {
            int have = available == null ? 0 : Math.max(0, available.getOrDefault(entry.getKey(), 0));
            int shortfall = entry.getValue() - have;
            if (shortfall > 0) result.put(entry.getKey(), shortfall);
        }
        return result;
    }
    private static Plan rejected(String why) { return new Plan(false, List.of(), Map.of(), why); }
}
