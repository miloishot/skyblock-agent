package io.github.bogdanvelicu.kelpie.agent.rotation;

/**
 * Pure angle and stroke arithmetic for {@link HandMouseModel}. No Minecraft or random state lives here.
 * Angles are degrees in Minecraft's yaw/pitch convention; yaw wraps to [-180, 180), pitch clamps to [-90, 90].
 */
public final class HandMath {
    private static final double LN2 = Math.log(2.0);

    private HandMath() {
    }

    /** Normalise an angle to [-180, 180). */
    public static float wrapDegrees(float degrees) {
        float d = degrees % 360f;
        if (d >= 180f) {
            d -= 360f;
        }
        if (d < -180f) {
            d += 360f;
        }
        return d;
    }

    public static float clampPitch(float pitch) {
        return Math.clamp(pitch, -90f, 90f);
    }

    /** Signed shortest yaw difference {@code to - from}, in [-180, 180). */
    public static float yawDelta(float from, float to) {
        return wrapDegrees(to - from);
    }

    /** Flat 2-D angular distance in degrees (yaw wrapped, pitch direct). */
    public static float angleDistance(float yawA, float pitchA, float yawB, float pitchB) {
        float dy = yawDelta(yawA, yawB);
        float dp = pitchB - pitchA;
        return (float) Math.sqrt(dy * dy + dp * dp);
    }

    /** The minimum-jerk progress curve 10t^3 - 15t^4 + 6t^5, clamped to [0,1]. */
    public static double minimumJerk(double t) {
        double x = Math.clamp(t, 0.0, 1.0);
        return x * x * x * (10.0 + x * (-15.0 + 6.0 * x));
    }

    /**
     * Vanilla-style mouse quantisation: f = sensitivity*0.6 + 0.2, degrees per mouse count = f^3 * 1.2.
     * Sensitivity is the game's 0..1 slider; values outside are clamped.
     */
    public static double degreesPerCount(float sensitivity) {
        double s = Math.clamp(sensitivity, 0f, 1f);
        double f = s * 0.6 + 0.2;
        return f * f * f * 1.2;
    }

    /** Fitts-like base duration (milliseconds) for a stroke of {@code distanceDeg}, before hand tempo/pitch cost. */
    public static double baseDurationMs(double distanceDeg) {
        double d = Math.max(0.0, distanceDeg);
        return 55.0 + 92.0 * (Math.log(1.0 + d / 5.5) / LN2);
    }

}
