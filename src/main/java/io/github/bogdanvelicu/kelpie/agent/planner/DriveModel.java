package io.github.bogdanvelicu.kelpie.agent.planner;

import java.util.EnumMap;
import java.util.Map;

/** Per-session drive levels (0..1). Pure data; sampling and drift live in {@link MoodSampler}. */
public record DriveModel(Map<Drive, Double> levels) {
    public enum Drive { CURIOSITY, MASTERY, WEALTH, PROGRESSION, ENERGY, SOCIAL }

    public DriveModel {
        EnumMap<Drive, Double> copy = new EnumMap<>(Drive.class);
        for (Drive d : Drive.values()) {
            Double v = levels == null ? null : levels.get(d);
            if (v == null || !Double.isFinite(v) || v < 0 || v > 1) {
                throw new IllegalArgumentException("drive " + d + " must be in [0,1]");
            }
            copy.put(d, v);
        }
        levels = Map.copyOf(copy);
    }

    public double level(Drive d) {
        return levels.get(d);
    }

    public static DriveModel neutral() {
        EnumMap<Drive, Double> m = new EnumMap<>(Drive.class);
        for (Drive d : Drive.values()) m.put(d, 0.5);
        return new DriveModel(m);
    }
}
