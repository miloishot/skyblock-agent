package io.github.bogdanvelicu.kelpie.agent.movement;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BridgeGeometryTest {
    @Test
    void southStepAimsDownAtExposedSideFaceAndStepTargetsNextBlockCenter() {
        BridgeGeometry.Placement p = BridgeGeometry.next(7, 100, 7, 0, 1, 1.62);
        assertEquals(7, p.supportX()); assertEquals(99, p.supportY()); assertEquals(8, p.supportZ());
        assertEquals(7.5, p.aimX(), 1e-9); assertEquals(99.5, p.aimY(), 1e-9); assertEquals(8.0, p.aimZ(), 1e-9);
        assertEquals(0f, p.yawDegrees(), 1e-4);
        assertTrue(p.pitchDegrees() > 70 && p.pitchDegrees() < 85);
        assertEquals(7.5, p.stepX(), 1e-9); assertEquals(100.0, p.stepY(), 1e-9); assertEquals(8.5, p.stepZ(), 1e-9);
    }

    @Test
    void westAndDiagonalValidationNeverProducesUnsafePlacement() {
        BridgeGeometry.Placement west = BridgeGeometry.next(7, 100, 7, -1, 0, 1.62);
        assertEquals(6, west.supportX()); assertEquals(7, west.supportZ());
        assertEquals(90f, west.yawDegrees(), 1e-4);
        assertTrue(west.pitchDegrees() > 0);
        assertThrows(IllegalArgumentException.class, () -> BridgeGeometry.next(7,100,7,1,1,1.62));
        assertThrows(IllegalArgumentException.class, () -> BridgeGeometry.next(7,100,7,0,0,1.62));
        assertThrows(IllegalArgumentException.class, () -> BridgeGeometry.next(7,100,7,0,1,Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> BridgeGeometry.next(7,100,7,0,1,-1));
    }
}
