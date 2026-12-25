package io.github.bogdanvelicu.kelpie.agent.movement;

/**
 * Pure safety gate for a straight, cardinal, same-level block bridge. It never places blocks: executor must still
 * select real inventory blocks, aim, place, and verify each block appeared before advancing. Unknown data fails closed.
 */
public final class BridgePlanner {
    public enum Status { NO_BRIDGE, BRIDGE, STOP }
    public record Policy(int maxGapBlocks, int minBuildY, int maxBuildY, int reserveBlocks, boolean onlyPrivateOrGarden) {
        public Policy {
            if (maxGapBlocks < 1 || maxGapBlocks > 64 || minBuildY < -64 || maxBuildY > 320 || maxBuildY < minBuildY || reserveBlocks < 0)
                throw new IllegalArgumentException("bridge policy invalid");
        }
        public static Policy defaultSafe() { return new Policy(24, 0, 256, 1, true); }
    }
    public record Cell(int groundY, boolean solidGround, boolean feetAir, boolean headAir, boolean fluidOrHazard) {
        public Cell {
            if (groundY < -128 || groundY > 512) throw new IllegalArgumentException("groundY invalid");
        }
    }
    public record Plan(Status status, int gapBlocks, int blocksRequired, String reason) {
        public boolean allowed() { return status == Status.BRIDGE; }
    }
    @FunctionalInterface public interface Terrain { Cell at(int x, int z); }

    private BridgePlanner() { }

    /**
     * Scan cells start+step .. start+step*length. The start cell is the player's current supported position.
     * Cells strictly between start and target must be an empty, uniform-level gap; target must be same-level solid.
     */
    public static Plan plan(int startX, int startY, int startZ, int stepX, int stepZ, int length, Terrain terrain,
                            int availableSolidBlocks, boolean privateOrGarden, Policy policy) {
        if (terrain == null || policy == null) return stop("missing_terrain_or_policy");
        if (Math.abs(stepX) + Math.abs(stepZ) != 1) return stop("bridge_must_be_cardinal_straight");
        if (length < 1 || length > 128) return stop("bridge_length_invalid");
        if (!Double.isFinite(startY) || startY < policy.minBuildY() || startY > policy.maxBuildY()) return stop("unsafe_build_level");
        if (policy.onlyPrivateOrGarden() && !privateOrGarden) return stop("bridge_context_not_private_or_garden");
        int gaps = 0;
        for (int i = 1; i <= length; i++) {
            int x = startX + stepX * i, z = startZ + stepZ * i;
            Cell c = terrain.at(x, z);
            if (c == null) return stop("unknown_terrain");
            if (c.fluidOrHazard()) return stop("hazard_over_gap");
            if (i < length) {
                if (c.solidGround()) {
                    if (c.groundY() == startY - 1) return noBridge();
                    return stop("non_uniform_gap_terrain");
                }
                if (!c.feetAir() || !c.headAir()) return stop("gap_not_clear");
                gaps++;
            } else {
                if (!c.solidGround() || c.groundY() != startY - 1) return stop("target_not_same_level_support");
                if (!c.feetAir() || !c.headAir()) return stop("target_not_clear");
            }
        }
        if (gaps == 0) return noBridge();
        if (gaps > policy.maxGapBlocks()) return stop("gap_exceeds_bridge_limit");
        long need = (long) gaps + policy.reserveBlocks();
        if (availableSolidBlocks < need || availableSolidBlocks < 0) return stop("insufficient_placeable_blocks");
        return new Plan(Status.BRIDGE, gaps, gaps, "straight_private_bridge_plan");
    }
    private static Plan noBridge() { return new Plan(Status.NO_BRIDGE, 0, 0, "walkable_ground_no_bridge_needed"); }
    private static Plan stop(String reason) { return new Plan(Status.STOP, 0, 0, reason); }
}
