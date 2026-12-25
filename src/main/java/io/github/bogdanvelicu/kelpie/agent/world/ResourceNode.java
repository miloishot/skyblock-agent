package io.github.bogdanvelicu.kelpie.agent.world;

/** One observed resource cell. Unobserved cells never become nodes; unsafe/contested nodes stay flagged and non-targetable. */
public record ResourceNode(int x, int y, int z, Kind kind, String species, boolean observed, boolean accessible,
                           boolean hazard, boolean contested, long observedAtMs, float confidence) {
    public enum Kind { TREE_LOG, ORE, CROP, DROPPED_ITEM, OTHER }

    public ResourceNode {
        species = species == null ? "" : species;
        if (!Float.isFinite(confidence) || confidence < 0 || confidence > 1) throw new IllegalArgumentException("confidence must be in [0,1]");
    }

    public boolean safeTarget() {
        return observed && accessible && !hazard && !contested;
    }
}
