package io.github.bogdanvelicu.kelpie.agent.rotation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandLookTest {
    @Test
    void firstGoalBecomesTheRestingAnchorAndSmallJitterIsIgnored() {
        HandLook look = new HandLook();
        float[] first = look.update(10f, 5f);
        assertEquals(10f, first[0], 0.001f);
        assertEquals(5f, first[1], 0.001f);
        assertTrue(look.resting());
        for (float jitter : new float[] {11.2f, 9.0f, 11.8f, 8.5f, 10.0f}) {
            float[] target = look.update(jitter, 5f);
            assertEquals(10f, target[0], 0.001f, "jitter should stay inside the dead zone");
            assertTrue(look.resting());
        }
    }

    @Test
    void realCornerLeavesRestGetsBoundedAnticipationLeadThenSettles() {
        HandLook look = new HandLook();
        look.update(0f, 5f);
        float[] corner = look.update(60f, 5f);
        assertFalse(look.resting());
        assertTrue(corner[0] > 60f && corner[0] <= 60f + HandLook.MAX_LEAD_DEGREES + 0.001f,
                "anticipation lead should be small and capped, got " + corner[0]);
        float[] next = look.update(60f, 5f);
        assertEquals(60f, next[0], 0.001f, "lead should not persist once the heading stops changing");
        assertEquals(5f, next[1], 0.001f);
        assertTrue(look.resting());
    }

    @Test
    void hysteresisReanchorsOnlyAfterLeavingTheExitZoneAndResetForgetsIt() {
        HandLook look = new HandLook();
        look.update(45f, 12f);
        assertEquals(45f, look.update(47f, 12f)[0], 0.001f, "2 degrees is still resting");
        float[] moved = look.update(48f, 12f);
        assertFalse(look.resting(), "beyond 2.5 degrees must re-anchor");
        assertTrue(moved[0] >= 48f, "re-anchored target should follow the new heading (plus possible small lead)");
        look.reset();
        float[] afterReset = look.update(-170f, -20f);
        assertEquals(-170f, afterReset[0], 0.001f);
        assertEquals(-20f, afterReset[1], 0.001f);
        assertTrue(look.resting());
    }

    @Test
    void pitchIsClampedAndNoLeadCrossesTheYawSeamAwkwardly() {
        HandLook look = new HandLook();
        assertEquals(90f, look.update(0f, 140f)[1], 0.001f);
        look.reset();
        look.update(179f, 0f);
        float[] wrapped = look.update(-179f, 0f);
        assertTrue(Math.abs(HandMath.yawDelta(179f, wrapped[0])) <= 2.001f,
                "a 2-degree seam cross should produce only a small target, got " + wrapped[0]);
    }
}
