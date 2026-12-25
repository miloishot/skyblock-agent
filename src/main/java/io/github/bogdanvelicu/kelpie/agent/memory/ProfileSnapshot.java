package io.github.bogdanvelicu.kelpie.agent.memory;

import java.util.List;
import java.util.Map;

/**
 * Passive, source-attributed account snapshot. Any field that could not be read is an {@link Observed} with null value,
 * zero confidence and {@code known() == false}; an empty list/map means the source was readable and empty.
 */
public final class ProfileSnapshot {
    public int schemaVersion = 1;
    public String observedAt = "";
    public String source = "passive-readings";
    public Observed<String> server;
    public Observed<String> island;
    public Observed<String> area;
    public Observed<String> subArea;
    public Observed<Coordinates> coords;
    public Observed<Double> purse;
    public Observed<Double> coins;
    public Observed<List<ItemInfo>> hotbar;
    public Observed<List<ItemInfo>> inventory;
    public Observed<List<ItemInfo>> equipment;
    public Observed<ItemInfo> pet;
    public Observed<Float> health;
    public Observed<Integer> mana;
    public Observed<Integer> maxMana;
    public Observed<List<String>> effects;
    public Observed<List<String>> sidebar;
    public Observed<List<String>> tab;
    public Observed<List<String>> visibleEntities;
    public Observed<ScreenInfo> screen;
    public Observed<List<String>> chat;
    public Observed<Map<String, Object>> minionIndicators;
    public Observed<Map<String, Integer>> cooldowns;
    public String classification = "UNKNOWN";
    public String classificationReason = "no readable account evidence";
    public double classificationConfidence;

    public record Observed<T>(T value, String source, String observedAt, float confidence) {
        public Observed {
            if (source == null || source.isBlank()) {
                throw new IllegalArgumentException("source must not be blank");
            }
            if (observedAt == null || observedAt.isBlank()) {
                throw new IllegalArgumentException("observedAt must not be blank");
            }
            if (!Float.isFinite(confidence) || confidence < 0f || confidence > 1f) {
                throw new IllegalArgumentException("confidence must be in [0,1]");
            }
            if (value == null && confidence != 0f) {
                throw new IllegalArgumentException("unknown observation must have zero confidence");
            }
        }

        public boolean known() {
            return value != null;
        }

        public static <T> Observed<T> of(T value, String source, String observedAt, float confidence) {
            if (value == null) {
                return unknown(source, observedAt);
            }
            return new Observed<>(value, source, observedAt, confidence);
        }

        public static <T> Observed<T> unknown(String source, String observedAt) {
            return new Observed<>(null, source, observedAt, 0f);
        }
    }

    public record Coordinates(double x, double y, double z) {
        public Coordinates {
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
                throw new IllegalArgumentException("coordinates must be finite");
            }
        }
    }

    public record ItemInfo(int slot, String name, List<String> lore) {
        public ItemInfo {
            lore = lore == null ? List.of() : List.copyOf(lore);
            name = name == null ? "" : name;
        }
    }

    public record SlotInfo(int index, String title, List<String> lore) {
        public SlotInfo {
            lore = lore == null ? List.of() : List.copyOf(lore);
            title = title == null ? "" : title;
        }
    }

    public record ScreenInfo(String title, List<SlotInfo> slots) {
        public ScreenInfo {
            title = title == null ? "" : title;
            slots = slots == null ? List.of() : List.copyOf(slots);
        }
    }
}
