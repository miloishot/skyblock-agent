package io.github.bogdanvelicu.kelpie.agent.build;

import io.github.bogdanvelicu.kelpie.agent.movement.BridgeGeometry;

/**
 * General tick-safe blueprint placement executor (not bridge-specific): uses BuildPlanner ordered targets and an
 * Access abstraction for positioning/equip/aim/place, requiring observed block presence before stepping/counting.
 */
public final class BuildTickExecutor {
    public enum Status { RUNNING, DONE, STOPPED }
    public interface Access {
        /** Called once before ticking: allows Access to avoid standing in any plan target cell (including later ones). */
        default void prepareForPlan(java.util.List<BuildPlanner.Target> targets) { }
        default boolean alignForTarget(int ordinal, BuildPlanner.Target target) { return true; }
        boolean prepareBlock(int ordinal, BuildPlanner.Target target);
        BridgeGeometry.Placement placementFor(int ordinal, BuildPlanner.Target target);
        void aimAt(int ordinal, BridgeGeometry.Placement placement);
        void requestPlace(int ordinal);
        boolean blockPresent(int ordinal, BuildPlanner.Target target, BridgeGeometry.Placement placement);
        void requestStep(int ordinal, BridgeGeometry.Placement placement);
        boolean standingOn(int ordinal, BridgeGeometry.Placement placement);
        /**
         * General building normally stays at its current standing position after a placement and navigates again on
         * the next target; bridge Access keeps the default false and steps onto the block it just placed.
         */
        default boolean advanceWithoutStepping(int ordinal, BuildPlanner.Target target, BridgeGeometry.Placement placement) { return false; }
        void releaseAll(String reason);
    }
    public record Progress(Status status, int placedBlocks, int requiredBlocks, String phase, String reason) { }
    private enum Phase { PREPARE, WAIT_BLOCK, WAIT_STEP, DONE, STOPPED }
    private final BuildPlanner.Plan plan;
    private final Access access;
    private final int maxWaitTicks;
    private Phase phase = Phase.PREPARE;
    private int placed, waitTicks;
    private String stopReason = "";
    private BridgeGeometry.Placement current;

    public BuildTickExecutor(BuildPlanner.Plan plan, Access access, int maxWaitTicks) {
        if (plan == null || access == null || maxWaitTicks < 1 || maxWaitTicks > 200) throw new IllegalArgumentException("plan/access/maxWait required");
        this.plan = plan; this.access = access; this.maxWaitTicks = maxWaitTicks;
        if (plan != null && plan.accepted()) access.prepareForPlan(plan.orderedTargets());
        if (!plan.accepted()) { phase = Phase.STOPPED; stopReason = "plan_rejected:" + plan.reason(); }
        else if (plan.orderedTargets().isEmpty()) { phase = Phase.DONE; }
    }
    public Progress tick() {
        if (phase == Phase.STOPPED) return snapshot("stopped", stopReason);
        if (phase == Phase.DONE) return snapshot("done", "build_completed_and_verified");
        try {
            return switch (phase) {
                case PREPARE -> prepare();
                case WAIT_BLOCK -> waitBlock();
                case WAIT_STEP -> waitStep();
                default -> snapshot("terminal", "terminal");
            };
        } catch (RuntimeException e) {
            String message = e.getMessage();
            return stop("access_exception_" + e.getClass().getSimpleName() + (message == null || message.isBlank() ? "" : ":" + message));
        }
    }
    private Progress prepare() {
        BuildPlanner.Target target = plan.orderedTargets().get(placed);
        if (!access.alignForTarget(placed, target)) {
            if (++waitTicks >= maxWaitTicks) return stop("alignment_timeout_step_" + placed);
            return snapshot("aligning_for_target", "waiting_for_safe_position");
        }
        waitTicks = 0;
        if (!access.prepareBlock(placed, target)) return stop("missing_block_or_source_for_step_" + placed);
        current = access.placementFor(placed, target);
        if (current == null) return stop("missing_placement_geometry_step_" + placed);
        access.aimAt(placed, current);
        access.requestPlace(placed);
        waitTicks = 0;
        phase = Phase.WAIT_BLOCK;
        return snapshot("waiting_for_observed_block", "place_requested");
    }
    private Progress waitBlock() {
        BuildPlanner.Target target = plan.orderedTargets().get(placed);
        if (access.blockPresent(placed, target, current)) {
            if (access.advanceWithoutStepping(placed, target, current)) return completePlacement();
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
            return completePlacement();
        }
        if (++waitTicks >= maxWaitTicks) return stop("standing_not_verified_step_" + placed);
        return snapshot("waiting_for_observed_standing", "not_standing_yet");
    }
    private Progress completePlacement() {
        placed++;
        current = null;
        if (placed >= plan.orderedTargets().size()) { phase = Phase.DONE; return snapshot("done", "build_completed_and_verified"); }
        phase = Phase.PREPARE;
        waitTicks = 0;
        return snapshot("placed_without_stepping", "next_target_ready");
    }
    private Progress stop(String why) {
        phase = Phase.STOPPED; stopReason = why;
        try { access.releaseAll(why); } catch (RuntimeException ignored) { }
        return snapshot("stopped", why);
    }
    private Progress snapshot(String p, String reason) {
        Status status = phase == Phase.STOPPED ? Status.STOPPED : phase == Phase.DONE ? Status.DONE : Status.RUNNING;
        return new Progress(status, placed, plan.accepted() ? plan.orderedTargets().size() : 0, p, reason);
    }
}
