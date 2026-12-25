package io.github.bogdanvelicu.kelpie.agent.rotation;

import java.util.SplittableRandom;

/**
 * One player's hand habits for a session. Draw from {@link #forSeed(long)} so sessions differ while tests with a
 * fixed seed reproduce exactly.
 *
 * @param tempo         speed multiplier (higher = quicker strokes)
 * @param accuracy      typical main-stroke miss as a fraction of travelled angle
 * @param overshootBias probability (0..1) that a main stroke lands past the target; otherwise it lands short
 * @param yawLaxity     horizontal miss multiplier (higher = looser horizontally)
 * @param pitchLaxity   vertical miss and duration multiplier (higher = slower/looser vertically)
 * @param reactionMs    typical pause before starting a newly seen target
 * @param liftThresholdDeg turns wider than this are split into strokes with a short mouse-lift pause
 * @param driftAmplitudeDeg bounded idle hand wander in degrees
 */
public record HandProfile(long seed, float tempo, float accuracy, float overshootBias, float yawLaxity,
                          float pitchLaxity, float reactionMs, float liftThresholdDeg, float driftAmplitudeDeg) {
    public HandProfile {
        if (tempo <= 0 || !Float.isFinite(tempo)) {
            throw new IllegalArgumentException("tempo must be finite and positive");
        }
        if (accuracy < 0 || accuracy > 0.5f || !Float.isFinite(accuracy)) {
            throw new IllegalArgumentException("accuracy must be in [0, 0.5]");
        }
        if (overshootBias < 0 || overshootBias > 1 || !Float.isFinite(overshootBias)) {
            throw new IllegalArgumentException("overshootBias must be in [0,1]");
        }
        if (yawLaxity <= 0 || pitchLaxity <= 0 || !Float.isFinite(yawLaxity) || !Float.isFinite(pitchLaxity)) {
            throw new IllegalArgumentException("laxity multipliers must be finite and positive");
        }
        if (reactionMs < 0 || !Float.isFinite(reactionMs)) {
            throw new IllegalArgumentException("reactionMs must be finite and non-negative");
        }
        if (liftThresholdDeg <= 1 || !Float.isFinite(liftThresholdDeg)) {
            throw new IllegalArgumentException("liftThresholdDeg must be > 1");
        }
        if (driftAmplitudeDeg < 0 || !Float.isFinite(driftAmplitudeDeg)) {
            throw new IllegalArgumentException("driftAmplitudeDeg must be finite and non-negative");
        }
    }

    /** Draw a plausible hand for this session. Values are deliberately modest; humanization is not a cheat bypass. */
    public static HandProfile forSeed(long seed) {
        SplittableRandom r = new SplittableRandom(seed ^ 0x5DEECE66DL);
        return new HandProfile(
                seed,
                0.86f + r.nextFloat() * 0.30f,          // tempo 0.86..1.16
                0.028f + r.nextFloat() * 0.020f,         // accuracy 2.8%..4.8% miss
                0.72f + r.nextFloat() * 0.18f,           // usually overshoot, sometimes short
                0.92f + r.nextFloat() * 0.16f,           // yaw laxity 0.92..1.08
                1.12f + r.nextFloat() * 0.22f,           // vertical cost 1.12..1.34
                110f + r.nextFloat() * 100f,             // reaction 110..210ms
                100f + r.nextFloat() * 50f,              // lift threshold 100..150 degrees
                0.10f + r.nextFloat() * 0.18f            // bounded idle drift 0.10..0.28 deg
        );
    }
}
