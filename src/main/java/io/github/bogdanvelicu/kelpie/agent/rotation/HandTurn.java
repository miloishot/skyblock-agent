package io.github.bogdanvelicu.kelpie.agent.rotation;

/**
 * Tick-rate adapter between {@code RotationManager} and {@link HandMouseModel}. Kelpie applies rotations once per
 * 50ms client tick; the model advances by that tick, quantises to whole mouse counts, and returns the applied angles
 * plus the actual per-tick movement for the manager's existing view interpolation. Pure (no Minecraft types).
 */
public final class HandTurn {
    public static final float TICK_SECONDS = 0.05f;

    private final HandMouseModel model;

    public HandTurn(long sessionSeed) {
        this.model = new HandMouseModel(sessionSeed);
    }

    public HandMouseModel model() {
        return model;
    }

    /**
     * Advance one tick toward the target. The actual applied angle is the sum of whole mouse counts emitted by the
     * model, so the returned {@code deltaYaw/deltaPitch} are also what the camera view interpolation should carry.
     */
    public Result tick(float currentYaw, float currentPitch, float targetYaw, float targetPitch, float sensitivity,
                       float maxDegreesPerTick) {
        HandMouseModel.Step step = model.step(currentYaw, currentPitch, targetYaw, targetPitch, TICK_SECONDS,
                sensitivity, false, maxDegreesPerTick);
        double degreesPerCount = HandMath.degreesPerCount(sensitivity);
        // Keep the applied yaw continuous across the ±180 seam, like Turn.smooth does: the delta is shortest-path,
        // but the stored angle may run past 180 so view interpolation never sees a 360-degree jump.
        float yaw = currentYaw + (float) (step.mouseYaw() * degreesPerCount);
        float pitch = HandMath.clampPitch(currentPitch + (float) (step.mousePitch() * degreesPerCount));
        float deltaYaw = HandMath.yawDelta(currentYaw, yaw);
        float deltaPitch = pitch - currentPitch;
        float stepDegrees = (float) Math.hypot(deltaYaw, deltaPitch);
        float remaining = HandMath.angleDistance(yaw, pitch, targetYaw, targetPitch);
        return new Result(yaw, pitch, deltaYaw, deltaPitch, stepDegrees, remaining, step.mouseYaw(), step.mousePitch(),
                step.moving(), step.lifting(), step.reacting());
    }

    /** Applied angles and motion metadata for one 50ms tick. */
    public record Result(float yaw, float pitch, float deltaYaw, float deltaPitch, float stepDegrees,
                         float remaining, int mouseYaw, int mousePitch, boolean moving, boolean lifting,
                         boolean reacting) {
    }
}
