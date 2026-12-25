package io.github.bogdanvelicu.kelpie.util.rotation;

import io.github.bogdanvelicu.kelpie.agent.rotation.HandMath;
import io.github.bogdanvelicu.kelpie.agent.rotation.HandTurn;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Task 6: the tick-rate HAND adapter the manager delegates to. */
class HandTurnTest {
    private static final float SENSITIVITY = 0.5f;
    private static final float DPC = (float) HandMath.degreesPerCount(SENSITIVITY);

    @Test
    void handTurnsReachTargetThroughWholeCountsWithinSpeedAndInterpolateContinuously() {
        HandTurn turn = new HandTurn(11L);
        float yaw = 0;
        float pitch = 0;
        float lastYaw = yaw;
        float lastPitch = pitch;
        float lastDeltaYaw = 0;
        float lastDeltaPitch = 0;
        float maxStep = 0;
        int moving = 0;
        int lifting = 0;
        int reacting = 0;
        int nonzeroCounts = 0;
        boolean reached = false;
        float finalRemaining = Float.MAX_VALUE;
        for (int i = 0; i < 800; i++) {
            HandTurn.Result r = turn.tick(yaw, pitch, 55f, 18f, SENSITIVITY, 14f);
            assertEquals(HandMath.wrapDegrees(yaw + r.mouseYaw() * DPC), HandMath.wrapDegrees(r.yaw()), 0.001);
            assertEquals(HandMath.clampPitch(pitch + r.mousePitch() * DPC), r.pitch(), 0.001);
            assertEquals(r.yaw() - yaw, r.deltaYaw(), 1e-3);
            assertEquals(r.pitch() - pitch, r.deltaPitch(), 1e-3);
            assertEquals(HandMath.angleDistance(r.yaw(), r.pitch(), 55f, 18f), r.remaining(), 0.001);
            maxStep = Math.max(maxStep, r.stepDegrees());
            if (r.moving()) moving++;
            if (r.lifting()) lifting++;
            if (r.reacting()) reacting++;
            if (r.mouseYaw() != 0 || r.mousePitch() != 0) nonzeroCounts++;

            // RotationManager.viewYaw/viewPitch use this exact Turn.between seam for every rendered frame.
            for (int k = 0; k <= 10; k++) {
                float t = k / 10f;
                float yv = Turn.between(lastYaw, r.yaw(), lastDeltaYaw, t);
                float pv = Turn.between(lastPitch, r.pitch(), lastDeltaPitch, t);
                assertTrue(yv >= Math.min(lastYaw, r.yaw()) - 0.001f && yv <= Math.max(lastYaw, r.yaw()) + 0.001f,
                        "yaw view left tick endpoints at tick " + i + " partial " + t);
                assertTrue(pv >= Math.min(lastPitch, r.pitch()) - 0.001f && pv <= Math.max(lastPitch, r.pitch()) + 0.001f,
                        "pitch view left tick endpoints at tick " + i + " partial " + t);
            }
            lastYaw = r.yaw();
            lastPitch = r.pitch();
            lastDeltaYaw = r.deltaYaw();
            lastDeltaPitch = r.deltaPitch();
            yaw = r.yaw();
            pitch = r.pitch();
            if (moving > 0 && !r.moving() && !r.lifting() && !r.reacting() && r.remaining() <= 0.36f) {
                reached = true;
                finalRemaining = r.remaining();
                break;
            }
        }
        assertTrue(reached, "hand turn should converge to its target");
        assertTrue(finalRemaining <= 0.36f);
        assertTrue(moving > 0 && reacting > 0, "natural hand should react and then move");
        assertTrue(nonzeroCounts > 0);
        assertTrue(maxStep <= 14f + DPC * 1.5f + 0.001f, "tick step exceeded speed ceiling: " + maxStep);
    }

    @Test
    void speedSettingIsAHardCeilingForALongWideTurn() {
        HandTurn turn = new HandTurn(19L);
        float yaw = 0;
        float pitch = 0;
        float maxStep = 0;
        boolean reached = false;
        int moving = 0;
        int lifts = 0;
        for (int i = 0; i < 1200; i++) {
            HandTurn.Result r = turn.tick(yaw, pitch, 140f, -20f, SENSITIVITY, 4f);
            maxStep = Math.max(maxStep, r.stepDegrees());
            assertTrue(r.stepDegrees() <= 4f + DPC * 1.5f + 0.001f,
                    "tick " + i + " moved " + r.stepDegrees() + " with a 4 deg/tick request");
            if (r.moving()) moving++;
            if (r.lifting()) lifts++;
            yaw = r.yaw();
            pitch = r.pitch();
            if (moving > 0 && !r.moving() && !r.lifting() && !r.reacting() && r.remaining() <= 0.36f) {
                reached = true;
                break;
            }
        }
        assertTrue(reached, "speed-capped wide turn should still settle");
        assertTrue(maxStep <= 4f + DPC * 1.5f + 0.001f);
        assertTrue(lifts > 0, "140-degree turn should include a lift with this hand");
    }

    @Test
    void lookAheadTargetChangeMidStrokeReaimsImmediately() {
        HandTurn turn = new HandTurn(23L);
        float yaw = 0;
        float pitch = 0;
        HandTurn.Result r = null;
        for (int i = 0; i < 40; i++) {
            r = turn.tick(yaw, pitch, 70f, 10f, SENSITIVITY, 14f);
            yaw = r.yaw();
            pitch = r.pitch();
            if (r.moving()) break;
        }
        assertTrue(r != null && r.moving(), "should start moving toward old target");
        // Advance two more ticks so the retarget happens mid-stroke, not on the stroke's first frame.
        for (int i = 0; i < 2; i++) {
            r = turn.tick(yaw, pitch, 70f, 10f, SENSITIVITY, 14f);
            yaw = r.yaw();
            pitch = r.pitch();
        }
        HandTurn.Result changed = turn.tick(yaw, pitch, -35f, -15f, SENSITIVITY, 14f);
        assertTrue(changed.moving(), "new look-ahead target should re-aim on the same tick");
        assertFalse(changed.reacting(), "mid-stroke retarget must not restart reaction latency");
        yaw = changed.yaw();
        pitch = changed.pitch();
        boolean reached = false;
        int reactAfter = 0;
        for (int i = 0; i < 800; i++) {
            r = turn.tick(yaw, pitch, -35f, -15f, SENSITIVITY, 14f);
            if (r.reacting()) reactAfter++;
            yaw = r.yaw();
            pitch = r.pitch();
            if (i > 2 && !r.moving() && !r.lifting() && !r.reacting() && r.remaining() <= 0.36f) {
                reached = true;
                break;
            }
        }
        assertTrue(reached, "re-aimed turn should settle on new target");
        assertEquals(0, reactAfter, "re-aim and corrections should not take another reaction pause");
        assertTrue(r.remaining() <= 0.36f);
    }

    @Test
    void yawWrapKeepsTickStepsAndViewInterpolationContinuous() {
        HandTurn turn = new HandTurn(29L);
        float yaw = 178f;
        float pitch = 0;
        float previousYaw = yaw;
        float previousDeltaYaw = 0;
        float maxRawStep = 0;
        boolean crossedSeam = false;
        boolean reached = false;
        for (int i = 0; i < 400; i++) {
            HandTurn.Result r = turn.tick(yaw, pitch, -170f, 0f, SENSITIVITY, 8f);
            float rawStep = r.yaw() - previousYaw;
            assertEquals(rawStep, r.deltaYaw(), 1e-3, "no 360-degree jump across the seam");
            maxRawStep = Math.max(maxRawStep, Math.abs(rawStep));
            assertTrue(Math.abs(rawStep) <= 8f + DPC * 1.5f + 0.001f, "raw step " + rawStep);
            if (r.yaw() > 180f) crossedSeam = true;
            for (int k = 0; k <= 10; k++) {
                float t = k / 10f;
                float v = Turn.between(previousYaw, r.yaw(), previousDeltaYaw, t);
                assertTrue(v >= Math.min(previousYaw, r.yaw()) - 0.001f
                        && v <= Math.max(previousYaw, r.yaw()) + 0.001f);
            }
            previousYaw = r.yaw();
            previousDeltaYaw = r.deltaYaw();
            yaw = r.yaw();
            pitch = r.pitch();
            if (Math.abs(rawStep) > 0.0001f) crossedSeam |= r.yaw() > 180f;
            if (!r.moving() && !r.lifting() && !r.reacting() && r.remaining() <= 0.36f && i > 1) {
                reached = true;
                break;
            }
        }
        assertTrue(reached, "wrap-crossing hand turn should settle");
        assertTrue(crossedSeam, "expected applied yaw to continue smoothly past +180");
        assertTrue(maxRawStep <= 8f + DPC * 1.5f + 0.001f);
    }
}
