package io.github.bogdanvelicu.kelpie.agent.movement;

/**
 * Pure place-verify-step state machine for an already-approved straight bridge plan. Each ordinal must be placed and
 * observed before a step is allowed; any failed verification/hazard/safety stop releases all owned inputs and ends
 * permanently. Game integration supplies the real inventory/aim/place/step observations through {@link Access}.
 */
public final class BridgeExecutor {
    public enum PlaceResult { APPEARED, NOT_APPEARED, HAZARD_OR_SAFETY_STOP }
    public enum StepResult { STANDING_ON_NEW_BLOCK, NOT_STANDING, HAZARD_OR_SAFETY_STOP }
    public interface Access {
        /** Select/equip a real placeable solid block for this ordinal; false means none available. */
        boolean prepareBlock(int ordinal);
        /** Aim/place exactly one block at the planned position, wait the bounded confirmation time and observe it. */
        PlaceResult placeAndObserve(int ordinal);
        /** Move one step onto the just-verified block and observe whether the player is standing on it. */
        StepResult stepAndObserve(int ordinal);
        /** Release every owned key/click/rotation, e.g. safety latch or verification failure. */
        void releaseAll(String reason);
    }
    public enum Status { RUNNING, DONE, STOPPED }
    public record Progress(Status status, int placedBlocks, int requiredBlocks, String reason) {
        public boolean blocking() { return status == Status.STOPPED; }
    }
    private final int required;
    private final Access access;
    private int placed;
    private boolean stopped;
    private String stopReason = "";

    /** Only a BridgePlanner BRIDGE decision can start; NO_BRIDGE/STOP never actuate. */
    public BridgeExecutor(BridgePlanner.Plan plan, Access access) {
        if (plan == null || access == null) throw new IllegalArgumentException("plan/access required");
        if (!plan.allowed()) {
            stopped = true;
            stopReason = "plan_not_bridge:" + plan.reason();
        }
        this.required = Math.max(0, plan.blocksRequired());
        this.access = access;
    }

    public Progress tick() {
        if (stopped) return new Progress(Status.STOPPED, placed, required, stopReason);
        if (placed >= required) return new Progress(Status.DONE, placed, required, "bridge_completed_and_verified");
        int ordinal = placed;
        if (!access.prepareBlock(ordinal)) return stop("no_placeable_block_for_step_" + ordinal);
        BridgeExecutor.PlaceResult place = access.placeAndObserve(ordinal);
        if (place == PlaceResult.HAZARD_OR_SAFETY_STOP) return stop("hazard_or_safety_stop_before_placement_verified");
        if (place != PlaceResult.APPEARED) return stop("placement_not_verified_step_" + ordinal);
        // Do not step until the block was actually observed at the planned position.
        StepResult step = access.stepAndObserve(ordinal);
        if (step == StepResult.HAZARD_OR_SAFETY_STOP) return stop("hazard_or_safety_stop_after_placement");
        if (step != StepResult.STANDING_ON_NEW_BLOCK) return stop("step_not_standing_on_new_block_" + ordinal);
        placed++;
        if (placed >= required) return new Progress(Status.DONE, placed, required, "bridge_completed_and_verified");
        return new Progress(Status.RUNNING, placed, required, "placed_and_standing");
    }
    private Progress stop(String why) {
        stopped = true;
        stopReason = why;
        try { access.releaseAll(why); } catch (RuntimeException ignored) { /* stopped latch still holds */ }
        return new Progress(Status.STOPPED, placed, required, why);
    }
    public Progress progress() { return new Progress(stopped ? Status.STOPPED : placed >= required ? Status.DONE : Status.RUNNING, placed, required, stopped ? stopReason : placed >= required ? "bridge_completed_and_verified" : "ready_or_running"); }
}
