package io.github.bogdanvelicu.kelpie.agent.planner;

import java.util.EnumMap;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Seeded per-session mood around a persisted bounded drift. Drift is tiny and clamped so no drive runs away across
 * sessions; callers may persist the returned map and supply it on the next session.
 */
public final class MoodSampler {
    public static final double MAX_DRIFT = 0.30;
    private static final double SESSION_NOISE = 0.12;

    private MoodSampler() {
    }

    public static DriveModel sample(long sessionSeed, Map<DriveModel.Drive, Double> persistedDrift) {
        SplittableRandom r = new SplittableRandom(sessionSeed ^ 0x6A09E667F3BCC909L);
        EnumMap<DriveModel.Drive, Double> m = new EnumMap<>(DriveModel.Drive.class);
        for (DriveModel.Drive d : DriveModel.Drive.values()) {
            double drift = clamp(persistedDrift == null ? 0 : persistedDrift.getOrDefault(d, 0.0), -MAX_DRIFT, MAX_DRIFT);
            double base = 0.52 + drift;
            double noise = (r.nextDouble() * 2 - 1) * SESSION_NOISE;
            m.put(d, clamp(base + noise, 0.05, 0.95));
        }
        return new DriveModel(m);
    }

    /**
     * Update bounded drift from recent satisfaction (positive = recently satisfied, negative = frustrated). Only a
     * small share is absorbed per session; result is clamped to ±MAX_DRIFT.
     */
    public static Map<DriveModel.Drive, Double> driftAfter(Map<DriveModel.Drive, Double> prior,
                                                           Map<DriveModel.Drive, Double> satisfaction) {
        EnumMap<DriveModel.Drive, Double> out = new EnumMap<>(DriveModel.Drive.class);
        for (DriveModel.Drive d : DriveModel.Drive.values()) {
            double old = clamp(prior == null ? 0 : prior.getOrDefault(d, 0.0), -MAX_DRIFT, MAX_DRIFT);
            double s = clamp(satisfaction == null ? 0 : satisfaction.getOrDefault(d, 0.0), -1, 1);
            out.put(d, clamp(old * 0.92 + s * 0.06, -MAX_DRIFT, MAX_DRIFT));
        }
        return Map.copyOf(out);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
