package io.github.bogdanvelicu.kelpie.agent.planner;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoodSamplerTest {
    @Test
    void seededMoodIsDeterministicAndVariesBySession() {
        DriveModel a = MoodSampler.sample(42, Map.of());
        DriveModel b = MoodSampler.sample(42, Map.of());
        DriveModel c = MoodSampler.sample(43, Map.of());
        assertEquals(a, b);
        assertNotEquals(a, c);
        for (DriveModel.Drive d : DriveModel.Drive.values()) {
            assertTrue(a.level(d) >= 0.05 && a.level(d) <= 0.95);
        }
    }

    @Test
    void persistedDriftShiftsMoodAndStaysBoundedAcrossManySessions() {
        Map<DriveModel.Drive, Double> drifted = Map.of(DriveModel.Drive.MASTERY, 0.25, DriveModel.Drive.ENERGY, -0.20);
        DriveModel base = MoodSampler.sample(7, Map.of());
        DriveModel shifted = MoodSampler.sample(7, drifted);
        assertTrue(shifted.level(DriveModel.Drive.MASTERY) > base.level(DriveModel.Drive.MASTERY));
        assertTrue(shifted.level(DriveModel.Drive.ENERGY) < base.level(DriveModel.Drive.ENERGY));

        Map<DriveModel.Drive, Double> drift = Map.of();
        EnumMap<DriveModel.Drive, Double> alwaysPositive = new EnumMap<>(DriveModel.Drive.class);
        for (DriveModel.Drive d : DriveModel.Drive.values()) alwaysPositive.put(d, 1.0);
        for (int i = 0; i < 500; i++) {
            drift = MoodSampler.driftAfter(drift, alwaysPositive);
            for (double v : drift.values()) {
                assertTrue(v >= -MoodSampler.MAX_DRIFT - 1e-9 && v <= MoodSampler.MAX_DRIFT + 1e-9);
                assertTrue(Math.abs(v) <= 0.300000001);
            }
        }
        assertTrue(drift.get(DriveModel.Drive.CURIOSITY) > 0);
        assertTrue(drift.get(DriveModel.Drive.CURIOSITY) <= MoodSampler.MAX_DRIFT);
    }

    @Test
    void extremePersistedDriftIsClampedBeforeSampling() {
        DriveModel high = MoodSampler.sample(3, Map.of(DriveModel.Drive.WEALTH, 100.0));
        for (DriveModel.Drive d : DriveModel.Drive.values()) {
            assertTrue(high.level(d) >= 0.05 && high.level(d) <= 0.95);
        }
    }
}
