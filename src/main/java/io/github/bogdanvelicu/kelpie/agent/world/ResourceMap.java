package io.github.bogdanvelicu.kelpie.agent.world;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Map keyed by WorldScope fingerprint; changing scope/fingerprint invalidates all stale nodes. */
public final class ResourceMap {
    public record WorldScope(String server, String island, String area, long fingerprint) {
        public WorldScope {
            if (server == null || server.isBlank() || island == null || island.isBlank()) throw new IllegalArgumentException("server/island required");
            area = area == null ? "" : area;
        }
    }

    private WorldScope scope;
    private final Map<Long, ResourceNode> nodes = new LinkedHashMap<>();

    public static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (y & 0xFFF) << 26) | (z & 0x3FFFFFFL);
    }

    public void reset(WorldScope newScope) {
        if (newScope == null) throw new IllegalArgumentException("scope required");
        scope = newScope;
        nodes.clear();
    }

    public WorldScope scope() { return scope; }

    public void put(ResourceNode node) {
        if (node == null) return;
        nodes.put(key(node.x(), node.y(), node.z()), node);
    }

    public void remove(int x, int y, int z) {
        nodes.remove(key(x, y, z));
    }

    public Optional<ResourceNode> at(int x, int y, int z) {
        return Optional.ofNullable(nodes.get(key(x, y, z)));
    }

    public List<ResourceNode> nodes() {
        List<ResourceNode> out = new ArrayList<>(nodes.values());
        out.sort(Comparator.comparingInt(ResourceNode::x).thenComparingInt(ResourceNode::y)
                .thenComparingInt(ResourceNode::z).thenComparing(ResourceNode::kind));
        return List.copyOf(out);
    }

    public List<ResourceNode> safeNodes() {
        return nodes.values().stream().filter(ResourceNode::safeTarget)
                .sorted(Comparator.comparingInt(ResourceNode::x).thenComparingInt(ResourceNode::y).thenComparingInt(ResourceNode::z))
                .toList();
    }

    public void removeChunk(int chunkX, int chunkZ) {
        nodes.values().removeIf(n -> Math.floorDiv(n.x(), 16) == chunkX && Math.floorDiv(n.z(), 16) == chunkZ);
    }

    public int size() { return nodes.size(); }

    public void clearNodes() { nodes.clear(); }

    public Collection<ResourceNode> values() { return nodes.values(); }
}
