package io.github.bogdanvelicu.kelpie.agent.memory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parameterized durable playbook learned from a successful supervised run. It stores goal/template/world/profile/tool
 * fingerprints, summary metrics and parameters — never key-by-key input playback or credentials.
 */
public record Playbook(int schemaVersion, String id, String goal, String templateId, String resourcePredicate,
                       String server, String island, String area, long worldFingerprint, String profileMarker,
                       String toolFingerprint, String areaSummary, List<String> routeSummary, double travelMedianTicks,
                       double chopMedianTicks, double waitMedianTicks, double yieldPerMinute, double xpPerMinute,
                       double completionTimeSeconds, int runs, List<String> stopConditions, Map<String, Object> parameters,
                       String lastVerifiedAt) {
    public record Context(String server, String island, String area, long worldFingerprint, String profileMarker,
                          String toolFingerprint) {
    }

    public Playbook {
        if (schemaVersion != 1) throw new IllegalArgumentException("unsupported playbook schema " + schemaVersion);
        if (id == null || !id.matches("[a-z][a-z0-9_-]{1,63}")) throw new IllegalArgumentException("invalid playbook id");
        if (blank(goal) || blank(templateId) || blank(resourcePredicate) || blank(server) || blank(island)
                || blank(profileMarker) || blank(toolFingerprint)) throw new IllegalArgumentException("playbook identity/fingerprint fields required");
        area = area == null ? "" : area;
        areaSummary = areaSummary == null ? "" : areaSummary;
        routeSummary = routeSummary == null ? List.of() : List.copyOf(routeSummary);
        stopConditions = stopConditions == null ? List.of() : List.copyOf(stopConditions);
        if (stopConditions.isEmpty()) throw new IllegalArgumentException("stopConditions required");
        parameters = parameters == null ? Map.of() : java.util.Collections.unmodifiableMap(new LinkedHashMap<>(parameters));
        if (!allFiniteNonNegative(travelMedianTicks, chopMedianTicks, waitMedianTicks, yieldPerMinute, xpPerMinute, completionTimeSeconds)) {
            throw new IllegalArgumentException("metrics must be finite non-negative");
        }
        if (runs < 1) throw new IllegalArgumentException("runs must be >= 1");
        if (blank(lastVerifiedAt)) throw new IllegalArgumentException("lastVerifiedAt required");
        try {
            java.time.Instant.parse(lastVerifiedAt);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("lastVerifiedAt must be ISO instant", e);
        }
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }
    private static boolean allFiniteNonNegative(double... values) {
        for (double v : values) if (!Double.isFinite(v) || v < 0) return false;
        return true;
    }

    /** True only when all world/profile/schema/tool fingerprints still match; otherwise re-survey/defer. */
    public boolean reusableIn(Context ctx) {
        return ctx != null && schemaVersion == 1 && server.equals(ctx.server()) && island.equals(ctx.island())
                && area.equals(ctx.area() == null ? "" : ctx.area()) && worldFingerprint == ctx.worldFingerprint()
                && profileMarker.equals(ctx.profileMarker()) && toolFingerprint.equals(ctx.toolFingerprint());
    }

    public String invalidationReason(Context ctx) {
        if (ctx == null) return "missing_context";
        if (schemaVersion != 1) return "schema_mismatch";
        if (!server.equals(ctx.server()) || !island.equals(ctx.island()) || !area.equals(ctx.area() == null ? "" : ctx.area())) return "world_location_changed";
        if (worldFingerprint != ctx.worldFingerprint()) return "world_fingerprint_changed";
        if (!profileMarker.equals(ctx.profileMarker())) return "profile_changed";
        if (!toolFingerprint.equals(ctx.toolFingerprint())) return "tool_changed";
        return "";
    }
}
