package io.github.bogdanvelicu.kelpie.agent.rotation;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandMouseModelTest {
    private static final float SENSITIVITY = 0.5f;
    private static final float DT = 1f / 60f;
    private static final double COUNTS_PER_DEGREE = HandMath.degreesPerCount(SENSITIVITY);

    @Test
    void sameSeedIsDeterministicAndDifferentSeedsVary() {
        HandProfile profile = HandProfile.forSeed(42);
        HandMouseModel a = new HandMouseModel(profile);
        HandMouseModel b = new HandMouseModel(profile);
        HandMouseModel c = new HandMouseModel(HandProfile.forSeed(43));
        float ay = 0, ap = 0, by = 0, bp = 0, cy = 0, cp = 0;
        boolean alsoDifferent = false;
        for (int i = 0; i < 360; i++) {
            float ty = i < 100 ? 42f : i < 230 ? -55f : 12f;
            float tp = i < 100 ? 12f : i < 230 ? -18f : 6f;
            HandMouseModel.Step sa = a.step(ay, ap, ty, tp, DT, SENSITIVITY, false);
            HandMouseModel.Step sb = b.step(by, bp, ty, tp, DT, SENSITIVITY, false);
            HandMouseModel.Step sc = c.step(cy, cp, ty, tp, DT, SENSITIVITY, false);
            assertEquals(sa, sb);
            if (!sa.equals(sc)) {
                alsoDifferent = true;
            }
            ay = applyYaw(ay, sa); ap = applyPitch(ap, sa);
            by = applyYaw(by, sb); bp = applyPitch(bp, sb);
            cy = applyYaw(cy, sc); cp = applyPitch(cp, sc);
        }
        assertTrue(alsoDifferent, "different session seeds should not produce identical motion");
        assertNotEquals(HandProfile.forSeed(42), HandProfile.forSeed(43));
        assertEquals(42L, profile.seed());
    }

    @Test
    void wideTurnSplitsIntoLiftPausesAndMultipleStrokes() {
        HandMouseModel model = new HandMouseModel(custom(0.035f, 0.80f, 0f, 45f, 0f, 1.25f));
        Run r = simulate(model, 0f, 0f, 100f, 0f, false, DT, 3000);
        assertTrue(r.settled, "wide turn should settle");
        assertTrue(r.liftingFrames > 0, "wide turn should contain mouse-lift pause frames");
        assertTrue(r.movingFrames > 0);
        assertTrue(r.movingSegments >= 2, "wide turn should use multiple movement segments");
        assertTrue(r.finalError <= HandMouseModel.NATURAL_SETTLE_DEGREES + 0.01f, "final error " + r.finalError);
    }

    @Test
    void naturalModeUsuallyOvershootsAndCorrectiveSettlingConverges() {
        HandMouseModel model = new HandMouseModel(custom(0.05f, 1.0f, 0f, 100f, 0f, 1.2f));
        Run r = simulate(model, 0f, 0f, 60f, 0f, false, DT, 3000);
        assertTrue(r.settled);
        assertTrue(r.maxYaw > 60.0f, "forced overshoot hand should cross the target once");
        assertTrue(r.finalError <= HandMouseModel.NATURAL_SETTLE_DEGREES + 0.01f,
                "corrections should settle, error " + r.finalError);
        assertTrue(r.retreatedAfterPeak, "overshoot must be followed by movement back toward the target");
    }

    @Test
    void quantisationCarriesResidualAndLosesNoProgress() {
        HandMouseModel model = new HandMouseModel(custom(0.04f, 0.8f, 0f, 100f, 0f, 1.2f));
        float tinyDt = 1f / 240f;
        Run r = simulate(model, 0f, 0f, 7.3f, 0f, false, tinyDt, 8000);
        assertTrue(r.settled, "small move should settle through carried fractional counts");
        assertTrue(r.zeroCountMovingFrames > 0, "tiny frames should round to zero counts sometimes");
        assertTrue(r.netYawCounts > 0, "carried residual should eventually emit mouse counts");
        assertTrue(Math.abs(r.finalError) <= HandMouseModel.NATURAL_SETTLE_DEGREES + 0.02f, "error " + r.finalError);
        assertEquals(Math.abs(r.netYawCounts) * COUNTS_PER_DEGREE, Math.abs(r.finalYaw), 0.002,
                "the simulated angle must equal the sum of whole emitted counts");
    }

    @Test
    void preciseModeIsImmediateMonotonicAndNeverOvershoots() {
        HandMouseModel model = new HandMouseModel(HandProfile.forSeed(123));
        Run r = simulate(model, 0f, 0f, 40f, 15f, true, DT, 1000);
        assertTrue(r.settled, "precise aim should converge");
        assertTrue(r.reactingFrames == 0, "precise aim has no decorative reaction pause");
        assertTrue(r.finalPitch <= 15f + 0.001f && r.finalYaw <= 40f + 0.001f, "must not overshoot");
        assertTrue(r.maxYaw <= 40f + 0.001f && r.maxPitch <= 15f + 0.001f, "no intermediate overshoot");
        assertTrue(r.monotonicYaw && r.monotonicPitch, "precise motion should be monotonic toward the target");
        float tolerance = Math.max(0.14f, (float) (COUNTS_PER_DEGREE * Math.sqrt(2.0)));
        assertTrue(Math.abs(r.finalError) <= tolerance + 0.001f, "error " + r.finalError);
    }

    @Test
    void pitchIsClampedToVanillaRange() {
        HandMouseModel model = new HandMouseModel(custom(0.03f, 0.8f, 0f, 100f, 0f, 1.25f));
        Run r = simulate(model, 0f, 0f, 0f, 130f, true, DT, 1500);
        assertTrue(r.settled);
        assertTrue(r.maxPitch <= 90f + 0.001f, "pitch must never exceed +90");
        assertTrue(r.finalPitch >= 90f - (float) COUNTS_PER_DEGREE - 0.001f, "should aim at the clamped +90");
    }

    @Test
    void verticalMovementIsSlowerThanEquivalentHorizontalMovement() {
        HandProfile p = custom(0f, 0.8f, 0f, 100f, 0f, 1.3f);
        Run horizontal = simulate(new HandMouseModel(p), 0f, 0f, 40f, 0f, false, DT, 2000);
        Run vertical = simulate(new HandMouseModel(p), 0f, 0f, 0f, 40f, false, DT, 2000);
        assertTrue(horizontal.settled && vertical.settled);
        assertTrue(vertical.movingFrames > horizontal.movingFrames,
                "vertical " + vertical.movingFrames + " should take more frames than horizontal " + horizontal.movingFrames);
    }

    @Test
    void reactionLatencyDelaysTheFirstMovement() {
        HandMouseModel model = new HandMouseModel(custom(0.035f, 0.8f, 150f, 100f, 0f, 1.2f));
        Run r = simulate(model, 0f, 0f, 30f, 0f, false, DT, 2000);
        assertTrue(r.settled);
        assertTrue(r.reactingFrames >= 6, "expected a visible reaction interval, got " + r.reactingFrames);
        assertTrue(r.firstMovingStep >= 7, "first movement at step " + r.firstMovingStep + " was too early");
        assertTrue(r.firstMovingStep <= 15, "reaction should finish within its hand bounds, step " + r.firstMovingStep);
    }

    @Test
    void idleDriftIsBoundedAndNotMonotonicRunaway() {
        HandMouseModel model = new HandMouseModel(custom(0f, 0.8f, 0f, 100f, 0.25f, 1.2f));
        float y = 0, p = 0;
        float maxAbsYaw = 0, maxAbsPitch = 0;
        int nonzero = 0;
        for (int i = 0; i < 1200; i++) {
            HandMouseModel.Step s = model.step(y, p, 0f, 0f, DT, SENSITIVITY, false);
            y = applyYaw(y, s); p = applyPitch(p, s);
            if (!s.moving() && !s.lifting() && !s.reacting()) {
                maxAbsYaw = Math.max(maxAbsYaw, Math.abs(y));
                maxAbsPitch = Math.max(maxAbsPitch, Math.abs(p));
                if (s.mouseYaw() != 0 || s.mousePitch() != 0) {
                    nonzero++;
                }
            }
        }
        assertTrue(nonzero > 0, "bounded idle drift should produce some subtle mouse activity");
        assertTrue(maxAbsYaw <= 0.25f + (float) COUNTS_PER_DEGREE + 0.002f, "idle yaw ran away: " + maxAbsYaw);
        assertTrue(maxAbsPitch <= 0.25f * 0.55f + (float) COUNTS_PER_DEGREE + 0.002f, "idle pitch ran away: " + maxAbsPitch);
    }

    @Test
    void targetChangeMidStrokeReaimsWithoutAnotherReactionPause() {
        HandMouseModel model = new HandMouseModel(custom(0.03f, 0.8f, 140f, 100f, 0f, 1.2f));
        float y = 0, p = 0;
        for (int i = 0; i < 14; i++) {
            HandMouseModel.Step s = model.step(y, p, 60f, 0f, DT, SENSITIVITY, false);
            y = applyYaw(y, s); p = applyPitch(p, s);
        }
        HandMouseModel.Step retarget = model.step(y, p, -30f, 0f, DT, SENSITIVITY, false);
        assertTrue(retarget.moving(), "a mid-stroke look-ahead target should re-aim immediately");
        assertFalse(retarget.reacting(), "should not restart reaction latency mid-stroke");
        y = applyYaw(y, retarget); p = applyPitch(p, retarget);
        int reactingAfter = 0;
        float movingSegments = 0;
        boolean wasMoving = retarget.moving();
        for (int i = 0; i < 2000; i++) {
            HandMouseModel.Step s = model.step(y, p, -30f, 0f, DT, SENSITIVITY, false);
            if (s.reacting()) reactingAfter++;
            if (s.moving() && !wasMoving) movingSegments++;
            wasMoving = s.moving();
            y = applyYaw(y, s); p = applyPitch(p, s);
        }
        assertEquals(0, reactingAfter, "the re-aim and subsequent corrections should not take a new reaction pause");
        assertTrue(Math.abs(HandMath.yawDelta(y, -30f)) <= HandMouseModel.NATURAL_SETTLE_DEGREES + 0.02f,
                "final yaw error " + HandMath.yawDelta(y, -30f));
    }

    @Test
    void rejectsInvalidFrameInputs() {
        HandMouseModel model = new HandMouseModel(1L);
        assertThrows(IllegalArgumentException.class, () -> model.step(0, 0, 10, 0, 0, SENSITIVITY, false));
        assertThrows(IllegalArgumentException.class, () -> model.step(0, 0, 10, 0, Float.NaN, SENSITIVITY, false));
        assertThrows(IllegalArgumentException.class, () -> model.step(0, 0, 10, 0, DT, -0.1f, false));
        assertThrows(IllegalArgumentException.class, () -> model.step(0, 0, 10, 0, DT, 1.1f, false));
    }

    @Test
    void perFramePerformanceIsFarBelowFrameBudget() {
        HandMouseModel model = new HandMouseModel(HandProfile.forSeed(9));
        for (int i = 0; i < 2000; i++) {
            model.step(0.1f, 0.1f, 30f, 10f, DT, SENSITIVITY, false);
        }
        int frames = 200_000;
        long start = System.nanoTime();
        for (int i = 0; i < frames; i++) {
            model.step(0.1f, 0.1f, 30f, 10f, DT, SENSITIVITY, (i & 255) == 0);
        }
        long elapsed = System.nanoTime() - start;
        double nsPerFrame = (double) elapsed / frames;
        System.out.printf(Locale.ROOT, "HandMouseModel performance: %.2f ns/frame (%d frames)%n", nsPerFrame, frames);
        assertTrue(nsPerFrame < 100_000.0, "per-frame update should be tiny, was " + nsPerFrame + " ns");
    }

    private static float applyYaw(float yaw, HandMouseModel.Step step) {
        return HandMath.wrapDegrees(yaw + (float) (step.mouseYaw() * HandMath.degreesPerCount(SENSITIVITY)));
    }

    private static float applyPitch(float pitch, HandMouseModel.Step step) {
        return HandMath.clampPitch(pitch + (float) (step.mousePitch() * HandMath.degreesPerCount(SENSITIVITY)));
    }

    private static HandProfile custom(float accuracy, float overshootBias, float reactionMs, float liftThreshold,
                                      float driftAmplitude, float pitchLaxity) {
        return new HandProfile(7L, 1.0f, accuracy, overshootBias, 1.0f, pitchLaxity, reactionMs, liftThreshold,
                driftAmplitude);
    }

    private static Run simulate(HandMouseModel model, float startYaw, float startPitch, float targetYaw,
                                float targetPitch, boolean precise, float dt, int maxSteps) {
        float yaw = HandMath.wrapDegrees(startYaw);
        float pitch = HandMath.clampPitch(startPitch);
        float targetY = HandMath.wrapDegrees(targetYaw);
        float targetP = HandMath.clampPitch(targetPitch);
        Run r = new Run();
        int quiet = 0;
        boolean wasMoving = false;
        for (int i = 0; i < maxSteps; i++) {
            float beforeYaw = yaw;
            float beforePitch = pitch;
            HandMouseModel.Step s = model.step(yaw, pitch, targetYaw, targetPitch, dt, SENSITIVITY, precise);
            yaw = applyYaw(yaw, s);
            pitch = applyPitch(pitch, s);
            r.steps = i + 1;
            r.netYawCounts += s.mouseYaw();
            if (s.moving()) {
                r.movingFrames++;
                if (s.mouseYaw() == 0 && s.mousePitch() == 0) {
                    r.zeroCountMovingFrames++;
                }
            }
            if (s.lifting()) r.liftingFrames++;
            if (s.reacting()) r.reactingFrames++;
            if (s.moving() && r.firstMovingStep < 0) r.firstMovingStep = i;
            if (s.moving() && !wasMoving) r.movingSegments++;
            wasMoving = s.moving();
            r.maxYaw = Math.max(r.maxYaw, yaw);
            r.maxPitch = Math.max(r.maxPitch, pitch);
            if (yaw + 1e-4f < beforeYaw && !precise) {
                if (r.maxYaw > startYaw) {
                    r.retreatedAfterPeak = true;
                }
            }
            if (precise) {
                if (yaw < beforeYaw - 1e-4f) r.monotonicYaw = false;
                if (pitch < beforePitch - 1e-4f) r.monotonicPitch = false;
            }
            float error = HandMath.angleDistance(yaw, pitch, targetY, targetP);
            r.finalYaw = yaw;
            r.finalPitch = pitch;
            r.finalError = error;
            float tolerance = precise ? Math.max(0.14f, (float) (COUNTS_PER_DEGREE * Math.sqrt(2.0)))
                    : HandMouseModel.NATURAL_SETTLE_DEGREES + 0.01f;
            boolean quietNow = !s.moving() && !s.lifting() && !s.reacting() && error <= tolerance;
            quiet = quietNow ? quiet + 1 : 0;
            if (quiet >= 24) {
                r.settled = true;
                break;
            }
        }
        if (!r.settled) {
            r.finalYaw = yaw;
            r.finalPitch = pitch;
            r.finalError = HandMath.angleDistance(yaw, pitch, targetY, targetP);
        }
        return r;
    }

    private static final class Run {
        int steps;
        int movingFrames;
        int liftingFrames;
        int reactingFrames;
        int zeroCountMovingFrames;
        int movingSegments;
        int firstMovingStep = -1;
        long netYawCounts;
        float finalYaw;
        float finalPitch;
        float finalError = Float.MAX_VALUE;
        float maxYaw = Float.NEGATIVE_INFINITY;
        float maxPitch = Float.NEGATIVE_INFINITY;
        boolean monotonicYaw = true;
        boolean monotonicPitch = true;
        boolean retreatedAfterPeak;
        boolean settled;
    }
}
