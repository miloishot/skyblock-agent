package io.github.bogdanvelicu.kelpie.agent.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Incremental nearest-first snapshot surveyor. Only observed/loaded resource cells become nodes; unobserved cells never
 * remove prior knowledge; a per-poll budget can pause/resume a chunk; unchanged snapshot versions are not rescanned;
 * client patches update individual cells; chunk unload and WorldScope fingerprint changes invalidate stale nodes.
 */
public final class Surveyor {
    public record ChunkKey(int x, int z) {
    }

    public record BlockObservation(int x, int y, int z, ResourceNode.Kind kind, String species, boolean removed,
                                   boolean observed, boolean loaded, boolean accessible, boolean hazard, boolean contested,
                                   float confidence) {
        public BlockObservation {
            species = species == null ? "" : species;
        }
    }

    public record ChunkSnapshot(ChunkKey key, long version, List<BlockObservation> blocks) {
        public ChunkSnapshot {
            blocks = blocks == null ? List.of() : List.copyOf(blocks);
        }
    }

    private final ResourceMap map = new ResourceMap();
    private ResourceMap.WorldScope scope;
    private final Map<ChunkKey, Long> completedVersion = new HashMap<>();
    private final Map<ChunkKey, Long> workingVersion = new HashMap<>();
    private final Map<ChunkKey, Integer> nextIndex = new HashMap<>();
    private final Set<ChunkKey> trackedChunks = new HashSet<>();

    public ResourceMap map() { return map; }
    public Set<ChunkKey> trackedChunks() { return Set.copyOf(trackedChunks); }

    public void enterWorld(ResourceMap.WorldScope newScope) {
        if (newScope == null) throw new IllegalArgumentException("scope required");
        if (!newScope.equals(scope)) {
            scope = newScope;
            map.reset(newScope);
            completedVersion.clear(); workingVersion.clear(); nextIndex.clear(); trackedChunks.clear();
        }
    }

    /**
     * Survey the supplied loaded chunk snapshots, nearest chunk first, consuming at most {@code budget}. Returns nodes
     * written this poll (not the whole map). A partially processed chunk resumes from its saved index next poll.
     */
    public List<ResourceNode> poll(ResourceMap.WorldScope newScope, List<ChunkSnapshot> snapshots, long observedAtMs,
                                   SurveyBudget budget) {
        if (newScope == null || snapshots == null || budget == null) throw new IllegalArgumentException("scope/snapshots/budget required");
        enterWorld(newScope);
        List<ChunkSnapshot> ordered = new ArrayList<>(snapshots);
        ordered.sort(Comparator.comparingLong((ChunkSnapshot s) -> (long) s.key().x() * s.key().x() + (long) s.key().z() * s.key().z())
                .thenComparingInt(s -> s.key().x()).thenComparingInt(s -> s.key().z()));
        List<ResourceNode> changed = new ArrayList<>();
        for (ChunkSnapshot snapshot : ordered) {
            if (budget.exhausted()) break;
            ChunkKey key = snapshot.key();
            if (completedVersion.getOrDefault(key, Long.MIN_VALUE) == snapshot.version()) continue;
            if (!Long.valueOf(snapshot.version()).equals(workingVersion.get(key))) {
                workingVersion.put(key, snapshot.version());
                nextIndex.put(key, 0);
            }
            int i = nextIndex.getOrDefault(key, 0);
            List<BlockObservation> blocks = snapshot.blocks();
            while (i < blocks.size() && budget.tryConsume()) {
                BlockObservation b = blocks.get(i++);
                if (b.observed() && b.loaded()) apply(b, observedAtMs, changed);
            }
            nextIndex.put(key, i);
            trackedChunks.add(key);
            if (i >= blocks.size()) {
                completedVersion.put(key, snapshot.version());
                workingVersion.remove(key);
                nextIndex.remove(key);
            }
        }
        return List.copyOf(changed);
    }

    /** Client block-change patch (already observed). Updates just the changed cells; no whole-area rescan. */
    public void patch(ResourceMap.WorldScope newScope, ChunkKey key, List<BlockObservation> changes, long observedAtMs) {
        if (changes == null) return;
        enterWorld(newScope);
        List<ResourceNode> ignored = new ArrayList<>();
        for (BlockObservation b : changes) {
            if (b.observed() && b.loaded()) apply(b, observedAtMs, ignored);
        }
        // The patched chunk snapshot is no longer "completed" at its old version; a newer snapshot will be re-read.
        completedVersion.remove(key);
        workingVersion.remove(key);
        nextIndex.remove(key);
        trackedChunks.add(key);
    }

    public void unload(ChunkKey key) {
        map.removeChunk(key.x(), key.z());
        completedVersion.remove(key); workingVersion.remove(key); nextIndex.remove(key); trackedChunks.remove(key);
    }

    private void apply(BlockObservation b, long observedAtMs, List<ResourceNode> changed) {
        if (b.removed()) {
            map.remove(b.x(), b.y(), b.z());
            return;
        }
        if (b.kind() == null) return;
        ResourceNode node = new ResourceNode(b.x(), b.y(), b.z(), b.kind(), b.species(), b.observed(), b.accessible(),
                b.hazard(), b.contested(), observedAtMs, b.confidence());
        map.put(node);
        changed.add(node);
    }
}
