package io.github.bogdanvelicu.kelpie.agent.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Groups connected observed tree-log cells into trees; tiny log piles are flagged and never safe harvest targets. */
public final class TreeGrouper {
    private TreeGrouper() {
    }

    public record TreeResource(String id, List<ResourceNode> logs, List<ResourceNode> trunk, List<ResourceNode> workPositions,
                               String species, boolean accessible, boolean hazard, boolean contested, boolean tinyPile,
                               double estimatedChopSeconds, float confidence, long observedAtMs) {
        public TreeResource {
            logs = List.copyOf(logs); trunk = List.copyOf(trunk); workPositions = List.copyOf(workPositions);
        }
        public boolean safeHarvestable() {
            return !tinyPile && accessible && !hazard && !contested;
        }
        public int logCount() { return logs.size(); }
    }

    private static final int[][] NEIGHBORS = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};

    public static List<TreeResource> group(List<ResourceNode> nodes) {
        if (nodes == null) return List.of();
        Map<Long, ResourceNode> logs = new HashMap<>();
        for (ResourceNode n : nodes) {
            if (n != null && n.observed() && n.kind() == ResourceNode.Kind.TREE_LOG) logs.put(ResourceMap.key(n.x(), n.y(), n.z()), n);
        }
        Set<Long> seen = new HashSet<>();
        List<TreeResource> out = new ArrayList<>();
        List<ResourceNode> all = new ArrayList<>(logs.values());
        all.sort(Comparator.comparingInt(ResourceNode::x).thenComparingInt(ResourceNode::y).thenComparingInt(ResourceNode::z));
        for (ResourceNode seed : all) {
            long seedKey = ResourceMap.key(seed.x(), seed.y(), seed.z());
            if (!seen.add(seedKey)) continue;
            List<ResourceNode> component = new ArrayList<>();
            ArrayDeque<ResourceNode> queue = new ArrayDeque<>();
            queue.add(seed);
            while (!queue.isEmpty()) {
                ResourceNode cur = queue.removeFirst();
                component.add(cur);
                for (int[] d : NEIGHBORS) {
                    ResourceNode nb = logs.get(ResourceMap.key(cur.x() + d[0], cur.y() + d[1], cur.z() + d[2]));
                    if (nb == null) continue;
                    long k = ResourceMap.key(nb.x(), nb.y(), nb.z());
                    if (seen.add(k)) queue.addLast(nb);
                }
            }
            component.sort(Comparator.comparingInt(ResourceNode::x).thenComparingInt(ResourceNode::y).thenComparingInt(ResourceNode::z));
            out.add(build(component));
        }
        out.sort(Comparator.comparing(TreeResource::id));
        return List.copyOf(out);
    }

    private static TreeResource build(List<ResourceNode> logs) {
        int minY = logs.stream().mapToInt(ResourceNode::y).min().orElse(0);
        List<ResourceNode> trunk = logs.stream().filter(n -> n.y() <= minY + 1).toList();
        String species = mode(logs);
        boolean accessible = logs.stream().allMatch(ResourceNode::accessible);
        boolean hazard = logs.stream().anyMatch(ResourceNode::hazard);
        boolean contested = logs.stream().anyMatch(ResourceNode::contested);
        boolean tiny = logs.size() < 3;
        double chop = logs.size() * 0.65;
        float confidence = (float) logs.stream().mapToDouble(ResourceNode::confidence).average().orElse(0);
        long observed = logs.stream().mapToLong(ResourceNode::observedAtMs).max().orElse(0);
        ResourceNode first = logs.get(0);
        String id = "tree:" + first.x() + "," + minY + "," + first.z() + "-" + logs.size();
        return new TreeResource(id, logs, trunk, trunk, species, accessible, hazard, contested, tiny, chop, confidence, observed);
    }

    private static String mode(List<ResourceNode> logs) {
        Map<String, Integer> counts = new HashMap<>();
        for (ResourceNode n : logs) counts.merge(n.species().isBlank() ? "unknown" : n.species(), 1, Integer::sum);
        return counts.entrySet().stream().sorted((a, b) -> b.getValue().equals(a.getValue())
                ? a.getKey().compareTo(b.getKey()) : Integer.compare(b.getValue(), a.getValue())).findFirst().orElseThrow().getKey();
    }
}
