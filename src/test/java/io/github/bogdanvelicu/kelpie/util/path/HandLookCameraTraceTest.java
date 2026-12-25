package io.github.bogdanvelicu.kelpie.util.path;

import io.github.bogdanvelicu.kelpie.agent.rotation.HandLook;
import io.github.bogdanvelicu.kelpie.agent.rotation.HandMath;
import io.github.bogdanvelicu.kelpie.agent.rotation.HandTurn;
import io.github.bogdanvelicu.kelpie.util.rotation.CameraSim;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Task 7 pure camera trace: the same walking lookahead step (straight then a 60-degree corner) through the existing
 * HumanLook+SMOOTH baseline and through HandLook+HAND. Metrics are peak tick speed, peak tick-to-tick angular
 * acceleration ("jerk" as measured by CameraSim), and settling time to within 2 degrees.
 */
class HandLookCameraTraceTest {
    private static final float SENSITIVITY = 0.5f;
    private static final float MAX_TURN = 14f;
    private static final float TARGET_PITCH = 5f;
    private static final int CORNER_TICK = 20;

    private record Trace(float peakSpeed, float peakJolt, int settleTicks, boolean arrived, float finalError) {
    }

    private static Trace humanBaseline(long seed, float targetYaw) {
        HumanLook look = new HumanLook(seed);
        CameraSim cam = new CameraSim(0, TARGET_PITCH);
        float peakSpeed = 0;
        float peakJolt = 0;
        int settle = -1;
        for (int t = 0; t < 90; t++) {
            float want = t < CORNER_TICK ? 0 : targetYaw;
            float[] a = look.update(want, TARGET_PITCH, false);
            float speed = look.turnSpeed(cam.off(a[0], a[1]));
            peakJolt = Math.max(peakJolt, cam.turn(a[0], a[1], speed));
            peakSpeed = Math.max(peakSpeed, cam.speed());
            float error = cam.off(want, TARGET_PITCH);
            if (t > CORNER_TICK + 1 && settle < 0 && error <= 2f) {
                settle = t - CORNER_TICK;
            }
        }
        float finalError = cam.off(targetYaw, TARGET_PITCH);
        return new Trace(peakSpeed, peakJolt, settle, settle >= 0, finalError);
    }

    private static Trace handLook(long seed, float targetYaw) {
        HandLook planner = new HandLook();
        HandTurn hand = new HandTurn(seed);
        float yaw = 0;
        float pitch = TARGET_PITCH;
        float prevDeltaYaw = 0;
        float prevDeltaPitch = 0;
        float peakSpeed = 0;
        float peakJolt = 0;
        int settle = -1;
        for (int t = 0; t < 140; t++) {
            float want = t < CORNER_TICK ? 0 : targetYaw;
            float[] target = planner.update(want, TARGET_PITCH);
            HandTurn.Result r = hand.tick(yaw, pitch, target[0], target[1], SENSITIVITY, MAX_TURN);
            peakSpeed = Math.max(peakSpeed, r.stepDegrees());
            peakJolt = Math.max(peakJolt, (float) Math.hypot(r.deltaYaw() - prevDeltaYaw,
                    r.deltaPitch() - prevDeltaPitch));
            prevDeltaYaw = r.deltaYaw();
            prevDeltaPitch = r.deltaPitch();
            yaw = r.yaw();
            pitch = r.pitch();
            float error = HandMath.angleDistance(yaw, pitch, targetYaw, TARGET_PITCH);
            if (t > CORNER_TICK + 1 && settle < 0 && error <= 2f) {
                settle = t - CORNER_TICK;
            }
        }
        float finalError = HandMath.angleDistance(yaw, pitch, targetYaw, TARGET_PITCH);
        return new Trace(peakSpeed, peakJolt, settle, settle >= 0 && finalError <= 1f, finalError);
    }

    @Test
    void handLookWalkingCornerIsSmootherThanHumanLookBaselineWithoutLosingArrival() {
        for (long seed = 1; seed <= 8; seed++) {
            Trace human = humanBaseline(seed, 60f);
            Trace hand = handLook(seed, 60f);
            if (seed == 1) {
                System.out.printf(Locale.ROOT,
                        "Walking camera trace seed=1 yaw 0->60: HumanLook peakSpeed=%.2f peakJolt=%.2f settle=%s err=%.3f; HandLook peakSpeed=%.2f peakJolt=%.2f settle=%s err=%.3f%n",
                        human.peakSpeed, human.peakJolt, human.settleTicks, human.finalError,
                        hand.peakSpeed, hand.peakJolt, hand.settleTicks, hand.finalError);
            }
            assertTrue(human.arrived, "baseline camera should arrive, seed " + seed);
            assertTrue(hand.arrived, "HandLook camera should arrive, seed " + seed + " error " + hand.finalError);
            assertTrue(hand.finalError <= 1.2f, "HandLook should settle within ~1 degree, seed " + seed + " error " + hand.finalError);
            assertTrue(hand.peakSpeed <= MAX_TURN + 0.3f, "HandLook exceeded configured speed ceiling: " + hand.peakSpeed);
            assertTrue(hand.peakJolt < human.peakJolt,
                    "HandLook should reduce peak angular acceleration, seed " + seed + ": hand " + hand.peakJolt
                            + " baseline " + human.peakJolt);
            assertTrue(hand.settleTicks <= 40, "HandLook should settle in a reasonable number of ticks, got " + hand.settleTicks);
        }
    }

    @Test
    void handLookWideWalkingTurnKeepsSmoothedCurveAndReachesTarget() {
        Trace hand = handLook(7, 140f);
        System.out.printf(Locale.ROOT,
                "Walking camera trace seed=7 yaw 0->140: HandLook peakSpeed=%.2f peakJolt=%.2f settle=%s err=%.3f%n",
                hand.peakSpeed, hand.peakJolt, hand.settleTicks, hand.finalError);
        assertTrue(hand.arrived, "wide HandLook turn should settle, error " + hand.finalError);
        assertTrue(hand.peakSpeed <= MAX_TURN + 0.3f);
        assertTrue(hand.peakJolt <= 10f, "wide turn acceleration should stay smooth, got " + hand.peakJolt);
    }
}
