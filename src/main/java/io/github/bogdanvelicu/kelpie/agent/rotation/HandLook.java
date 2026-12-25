package io.github.bogdanvelicu.kelpie.agent.rotation;

/**
 * Walking-camera look target planner for the opt-in HandLook mode. It takes the direction from the existing
 * {@code WalkSteer} look-ahead point (already eased around corners) and adds only the camera-side polish:
 * a dead-zone/rest hysteresis so tiny heading jitter does not cause constant re-aim, and a bounded anticipation
 * lead while the desired heading is moving around an upcoming corner. The actual motion curve, bow, overshoot and
 * bounded idle drift come from {@link HandMouseModel} through the manager's {@code Easing.HAND}.
 *
 * <p>This class never chooses movement keys. {@code WalkSteer} keeps using the player's actual yaw every tick, so
 * strafing and forward direction remain independent of where the camera is still turning.
 */
public final class HandLook {
    /** Enter resting when the goal is within this many degrees of the current anchor. */
    public static final float REST_ENTER_DEGREES = 1.0f;
    /** Leave resting and adopt a new anchor once the goal is this far from it. */
    public static final float REST_EXIT_DEGREES = 2.5f;
    /** Maximum corner anticipation lead, degrees. */
    public static final float MAX_LEAD_DEGREES = 2.0f;
    private static final float LEAD_GAIN = 0.75f;
    private static final float LEAD_SMOOTHING = 0.5f;

    private boolean has;
    private boolean resting = true;
    private float anchorYaw;
    private float anchorPitch;
    private float lastWantYaw;
    private float leadYaw;

    /**
     * Convert the walking look-ahead direction into a HandLook target for this tick.
     *
     * @param wantYaw   desired camera yaw from WalkSteer's look-ahead/corner aim (wrapped internally)
     * @param wantPitch desired camera pitch for the upcoming move type (clamped internally)
     * @return {targetYaw, targetPitch}
     */
    public float[] update(float wantYaw, float wantPitch) {
        float want = HandMath.wrapDegrees(wantYaw);
        float pitch = HandMath.clampPitch(wantPitch);
        if (!has) {
            has = true;
            resting = true;
            anchorYaw = want;
            anchorPitch = pitch;
            lastWantYaw = want;
            leadYaw = 0f;
            return new float[] {anchorYaw, anchorPitch};
        }
        float change = HandMath.yawDelta(lastWantYaw, want);
        lastWantYaw = want;
        if (Math.abs(change) < 0.03f) {
            leadYaw = 0f;
        } else {
            float wantedLead = Math.clamp(change * LEAD_GAIN, -MAX_LEAD_DEGREES, MAX_LEAD_DEGREES);
            leadYaw += (wantedLead - leadYaw) * LEAD_SMOOTHING;
        }
        float off = HandMath.angleDistance(anchorYaw, anchorPitch, want, pitch);
        if (resting) {
            if (off > REST_EXIT_DEGREES) {
                anchorYaw = want;
                anchorPitch = pitch;
                resting = false;
            }
        } else {
            anchorYaw = want;
            anchorPitch = pitch;
            if (off < REST_ENTER_DEGREES) {
                resting = true;
            }
        }
        float lead = resting ? 0f : Math.clamp(leadYaw, -MAX_LEAD_DEGREES, MAX_LEAD_DEGREES);
        return new float[] {HandMath.wrapDegrees(anchorYaw + lead), anchorPitch};
    }

    /** True while the planner is anchored and ignoring small heading jitter. */
    public boolean resting() {
        return resting;
    }

    /** Forget the anchor, trend and rest state (new path/walk). */
    public void reset() {
        has = false;
        resting = true;
        leadYaw = 0f;
    }
}
