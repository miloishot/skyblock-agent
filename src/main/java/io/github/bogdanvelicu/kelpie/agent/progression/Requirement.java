package io.github.bogdanvelicu.kelpie.agent.progression;

/** One pure prerequisite. Unknown requirements are never assumed satisfied. */
public record Requirement(Kind kind, String target, double required, String detail) {
    public enum Kind { MATERIAL, COLLECTION, SKILL, UNLOCK, LOCATION, UNKNOWN }

    public Requirement {
        if (kind == null) throw new IllegalArgumentException("kind required");
        target = target == null ? "" : target;
        detail = detail == null ? "" : detail;
        if (!Double.isFinite(required) || required < 0) throw new IllegalArgumentException("required must be finite/non-negative");
    }

    public static Requirement material(String item, double quantity) {
        return new Requirement(Kind.MATERIAL, item, quantity, "hold " + quantity + " " + item);
    }

    public static Requirement collection(String collection, int tier) {
        return new Requirement(Kind.COLLECTION, collection, tier, "reach " + collection + " collection tier " + tier);
    }

    public static Requirement skill(String skill, int level) {
        return new Requirement(Kind.SKILL, skill, level, "reach " + skill + " skill level " + level);
    }

    public static Requirement unlock(String id) {
        return new Requirement(Kind.UNLOCK, id, 1, "unlock " + id);
    }

    public static Requirement location(String id) {
        return new Requirement(Kind.LOCATION, id, 1, "access location " + id);
    }

    public static Requirement unknown(String detail) {
        return new Requirement(Kind.UNKNOWN, "", 1, detail == null ? "unknown prerequisite" : detail);
    }

    public boolean satisfied(ProgressState s) {
        return switch (kind) {
            case MATERIAL -> s.items().getOrDefault(target, 0.0) + 1e-6 >= required;
            case COLLECTION -> s.collectionTiers().getOrDefault(target, 0) >= (int) Math.ceil(required);
            case SKILL -> s.skillLevels().getOrDefault(target, 0) >= (int) Math.ceil(required);
            case UNLOCK -> s.unlocked().contains(target);
            case LOCATION -> s.locations().contains(target);
            case UNKNOWN -> false;
        };
    }

    public double current(ProgressState s) {
        return switch (kind) {
            case MATERIAL -> s.items().getOrDefault(target, 0.0);
            case COLLECTION -> s.collectionTiers().getOrDefault(target, 0);
            case SKILL -> s.skillLevels().getOrDefault(target, 0);
            case UNLOCK -> s.unlocked().contains(target) ? 1 : 0;
            case LOCATION -> s.locations().contains(target) ? 1 : 0;
            case UNKNOWN -> 0;
        };
    }

    public double deficit(ProgressState s) {
        return Math.max(0, required - current(s));
    }
}
