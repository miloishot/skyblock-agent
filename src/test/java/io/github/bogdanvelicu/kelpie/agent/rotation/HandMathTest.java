package io.github.bogdanvelicu.kelpie.agent.rotation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandMathTest {
    @Test
    void minimumJerkStartsAndEndsStillAndIsSymmetric() {
        assertEquals(0.0, HandMath.minimumJerk(0));
        assertEquals(0.5, HandMath.minimumJerk(0.5), 1e-12);
        assertEquals(1.0, HandMath.minimumJerk(1));
        double previous = 0;
        for (int i = 1; i <= 100; i++) {
            double v = HandMath.minimumJerk(i / 100.0);
            assertTrue(v >= previous, "minimum-jerk curve must be monotonic");
            previous = v;
        }
        assertEquals(1.0 - HandMath.minimumJerk(0.25), HandMath.minimumJerk(0.75), 1e-12);
    }

    @Test
    void yawWrapsAndPitchClamps() {
        assertEquals(-170f, HandMath.wrapDegrees(190f));
        assertEquals(170f, HandMath.wrapDegrees(-190f));
        assertEquals(0f, HandMath.wrapDegrees(360f));
        assertEquals(-179f, HandMath.wrapDegrees(181f));
        assertEquals(-180f, HandMath.wrapDegrees(-180f));
        assertEquals(-20f, HandMath.yawDelta(170f, 150f));
        assertEquals(90f, HandMath.clampPitch(180f));
        assertEquals(-90f, HandMath.clampPitch(-180f));
        assertEquals(33f, HandMath.clampPitch(33f));
    }

    @Test
    void sensitivityUsesVanillaCubicFormula() {
        assertEquals(0.15, HandMath.degreesPerCount(0.5f), 0.0005);
        assertEquals(0.0096, HandMath.degreesPerCount(0f), 0.0005);
        assertEquals(0.6144, HandMath.degreesPerCount(1f), 0.0005);
        assertEquals(HandMath.degreesPerCount(1f), HandMath.degreesPerCount(2f), 1e-9);
        double prev = 0;
        for (int i = 0; i <= 10; i++) {
            double v = HandMath.degreesPerCount(i / 10f);
            assertTrue(v > prev);
            prev = v;
        }
    }

    @Test
    void fittsDurationGrowsWithDistance() {
        assertTrue(HandMath.baseDurationMs(5) < HandMath.baseDurationMs(45));
        assertTrue(HandMath.baseDurationMs(45) < HandMath.baseDurationMs(120));
        assertEquals(55.0, HandMath.baseDurationMs(0), 1e-9);
    }
}
