package io.github.bogdanvelicu.kelpie.agent.movement;

/**
 * Tick-driven version of the bridge place→verify→step protocol for a real client (never blocks the render thread).
 * Each tick advances at most one phase; only observed block presence may release a step request, and only observed
 * standing may count a block. Failures/timeouts release all owned inputs and latch STOPPED permanently.
 */
public final class BridgeTickExecutor {
    public enum Status { RUNNING, DONE, STOPPED }
    public interface Access {
        /** Optional tick-safe edge/aim positioning before a block ordinal; false means wait. */
        default boolean alignForPlacement(int ordinal) { return true; }
        boolean prepareBlock(int ordinal);
        BridgeGeometry.Placement placementFor(int ordinal);
        void aimAt(int ordinal, BridgeGeometry.Placement placement);
        void requestPlace(int ordinal);
        /** Observe the real world; true only if the planned support block is actually present. */
        boolean blockPresent(int ordinal, BridgeGeometry.Placement placement);
        void requestStep(int ordinal, BridgeGeometry.Placement placement);
        /** Observe the real player; true only if standing on the just-placed support block. */
        boolean standingOn(int ordinal, BridgeGeometry.Placement placement);
        void releaseAll(String reason);
    }
    public record Progress(Status status, int placedBlocks, int requiredBlocks, String phase, String reason) {
        public boolean blocking() { return status == Status.STOPPED; }
    }
    private enum Phase { PREPARE, WAIT_BLOCK, WAIT_STEP, DONE, STOPPED }
    private final int required;
    private final Access access;
    private final int maxWaitTicks;
    private Phase phase = Phase.PREPARE;
    private int placed, waitTicks;
    private String stopReason = "";
    private BridgeGeometry.Placement current;

    public BridgeTickExecutor(BridgePlanner.Plan plan, Access access, int maxWaitTicks) {
        if (plan == null || access == null) throw new IllegalArgumentException("plan/access required");
        if (maxWaitTicks < 1 || maxWaitTicks > 200) throw new IllegalArgumentException("maxWaitTicks out of bounds");
        this.required = Math.max(0, plan.blocksRequired());
        this.access = access;
        this.maxWaitTicks = maxWaitTicks;
        if (!plan.allowed()) { phase = Phase.STOPPED; stopReason = "plan_not_bridge:" + plan.reason(); }
        else if (required == 0) phase = Phase.DONE;
    }

    public Progress tick() {
        if (phase == Phase.STOPPED) return snapshot("stopped", stopReason);
        if (phase == Phase.DONE) return snapshot("done", "bridge_completed_and_verified");
        try {
            return switch (phase) {
                case PREPARE -> prepare();
                case WAIT_BLOCK -> waitBlock();
                case WAIT_STEP -> waitStep();
                default -> snapshot("terminal", "terminal");
            };
        } catch (RuntimeException e) {
            return stop("access_exception_" + e.getClass().getSimpleName());
        }
    }

    private Progress prepare() {
        int ordinal = placed;
        if (!access.alignForPlacement(ordinal)) {
            if (++waitTicks >= maxWaitTicks) return stop("alignment_timeout_step_" + ordinal);
            return snapshot("aligning_for_placement", "waiting_for_safe_edge_alignment");
        }
        waitTicks = 0;
        if (!access.prepareBlock(ordinal)) return stop("no_placeable_block_for_step_" + ordinal);
        current = access.placementFor(ordinal);
        if (current == null) return stop("missing_placement_geometry_" + ordinal);
        access.aimAt(ordinal, current);
        access.requestPlace(ordinal);
        waitTicks = 0;
        phase = Phase.WAIT_BLOCK;
        return snapshot("waiting_for_observed_block", "place_requested");
    }

    private Progress waitBlock() {
        if (access.blockPresent(placed, current)) {
            access.requestStep(placed, current);
            waitTicks = 0;
            phase = Phase.WAIT_STEP;
            return snapshot("waiting_for_observed_standing", "block_verified_step_requested");
        }
        if (++waitTicks >= maxWaitTicks) return stop("placement_not_verified_step_" + placed);
        return snapshot("waiting_for_observed_block", "block_not_present_yet");
    }

    private Progress waitStep() {
        if (access.standingOn(placed, current)) {
            placed++;
            current = null;
            if (placed >= required) { phase = Phase.DONE; return snapshot("done", "bridge_completed_and_verified"); }
            phase = Phase.PREPARE;
            waitTicks = 0;
            return snapshot("placed_and_standing", "next_block_ready");
        }
        if (++waitTicks >= maxWaitTicks) return stop("standing_not_verified_step_" + placed);
        return snapshot("waiting_for_observed_standing", "not_standing_yet");
    }

    private Progress stop(String why) {
        phase = Phase.STOPPED;
        stopReason = why;
        try { access.releaseAll(why); } catch (RuntimeException ignored) { /* latch stays stopped */ }
        return snapshot("stopped", why);
    }
    private Progress snapshot(String p, String reason) { return new Progress(phase == Phase.STOPPED ? Status.STOPPED : phase == Phase.DONE ? Status.DONE : Status.RUNNING, placed, required, p, reason); }
    public Progress progress() { return snapshot(phase.name().toLowerCase(), phase == Phase.STOPPED ? stopReason : "progress"); }
}
