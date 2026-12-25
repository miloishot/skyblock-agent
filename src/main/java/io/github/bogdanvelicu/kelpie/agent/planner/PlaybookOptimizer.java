package io.github.bogdanvelicu.kelpie.agent.planner;

import io.github.bogdanvelicu.kelpie.agent.memory.Playbook;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure local optimizer over repeated verified traces. Safety-stopped/incomplete runs can never become the best plan.
 * It only chooses parameterized route/settings data; zero cloud/model/transport calls exist here.
 */
public final class PlaybookOptimizer {
    public record Run(String variant, double yieldPerMinute, double xpPerMinute, double completionTimeSeconds, int stops,
                      double travelMedianTicks, double chopMedianTicks, double waitMedianTicks, boolean safetyStop,
                      boolean verifiedComplete, List<String> routeSummary, Map<String, Object> parameters) {
        public Run {
            if (variant == null || variant.isBlank()) variant = "unnamed";
            if (!Double.isFinite(yieldPerMinute) || yieldPerMinute < 0 || !Double.isFinite(xpPerMinute) || xpPerMinute < 0
                    || !Double.isFinite(completionTimeSeconds) || completionTimeSeconds < 0 || stops < 0
                    || !Double.isFinite(travelMedianTicks) || travelMedianTicks < 0 || !Double.isFinite(chopMedianTicks) || chopMedianTicks < 0
                    || !Double.isFinite(waitMedianTicks) || waitMedianTicks < 0) throw new IllegalArgumentException("run metrics invalid");
            routeSummary = routeSummary == null ? List.of() : List.copyOf(routeSummary);
            parameters = parameters == null ? Map.of() : Map.copyOf(parameters);
        }

        public double score() {
            return yieldPerMinute + 0.1 * xpPerMinute - 0.01 * completionTimeSeconds - 0.25 * stops;
        }
    }

    public record Decision(Playbook best, boolean improved, String reason, List<String> rejectedVariants,
                           List<String> underperformingVariants, String nextAlternative, boolean safetyOverride) {
        public Decision {
            rejectedVariants = List.copyOf(rejectedVariants);
            underperformingVariants = List.copyOf(underperformingVariants);
        }
    }

    private static final List<String> BOUNDED_ALTERNATIVES = List.of("dense-first", "short-hop", "nearby-sparse");

    private PlaybookOptimizer() {
    }

    public static Decision optimize(Playbook base, List<Run> runs) {
        if (base == null || runs == null) throw new IllegalArgumentException("base and runs required");
        double baseScore = score(base);
        List<String> rejected = new ArrayList<>();
        List<String> underperforming = new ArrayList<>();
        List<Run> eligible = new ArrayList<>();
        boolean safetyOverride = false;
        for (Run r : runs) {
            if (r.safetyStop()) {
                safetyOverride = true;
                if (!rejected.contains(r.variant())) rejected.add(r.variant());
                continue;
            }
            if (!r.verifiedComplete()) continue;
            eligible.add(r);
            if (r.score() + 1e-9 < baseScore * 0.85 && !underperforming.contains(r.variant())) underperforming.add(r.variant());
        }
        Set<String> tested = new java.util.HashSet<>();
        for (Run r : runs) tested.add(r.variant());
        String next = nextAlternative(base, tested);
        if (eligible.isEmpty()) {
            return new Decision(base, false, safetyOverride ? "safety_stop_overrides_optimization" : "no_verified_complete_run",
                    rejected, underperforming, next, safetyOverride);
        }
        eligible.sort((a, b) -> {
            int c = Double.compare(b.score(), a.score());
            if (c != 0) return c;
            c = Double.compare(b.yieldPerMinute(), a.yieldPerMinute());
            return c != 0 ? c : a.variant().compareTo(b.variant());
        });
        Run bestRun = eligible.get(0);
        if (bestRun.score() <= baseScore + 1e-9) {
            return new Decision(base, false, "kept_baseline_no_verified_improvement", rejected, underperforming, next, safetyOverride);
        }
        Map<String, Object> params = new LinkedHashMap<>(bestRun.parameters());
        params.putIfAbsent("variant", bestRun.variant());
        Playbook improved = new Playbook(1, base.id(), base.goal(), base.templateId(), base.resourcePredicate(),
                base.server(), base.island(), base.area(), base.worldFingerprint(), base.profileMarker(), base.toolFingerprint(),
                base.areaSummary(), bestRun.routeSummary().isEmpty() ? base.routeSummary() : bestRun.routeSummary(),
                bestRun.travelMedianTicks(), bestRun.chopMedianTicks(), bestRun.waitMedianTicks(), bestRun.yieldPerMinute(),
                bestRun.xpPerMinute(), bestRun.completionTimeSeconds(), base.runs() + 1, base.stopConditions(), params,
                base.lastVerifiedAt());
        return new Decision(improved, true, "best_verified_local_run:" + bestRun.variant(), rejected, underperforming, next, safetyOverride);
    }

    /** True only after enough verified traces repeatedly underperform the stored baseline by >15%. */
    public static boolean recommendDiscard(Playbook base, List<Run> runs, int minVerifiedRuns) {
        if (base == null || runs == null || minVerifiedRuns < 1) return false;
        double baseScore = score(base);
        int eligible = 0;
        for (Run r : runs) {
            if (!r.verifiedComplete() || r.safetyStop()) continue;
            eligible++;
            if (r.score() + 1e-9 >= baseScore * 0.85) return false;
        }
        return eligible >= minVerifiedRuns;
    }

    /** Next bounded local alternative that has not been tested yet; null once all are exhausted. */
    public static String nextAlternative(Playbook base, Set<String> testedVariants) {
        Set<String> tested = testedVariants == null ? Set.of() : testedVariants;
        Object current = base == null ? null : base.parameters().get("variant");
        for (String alt : BOUNDED_ALTERNATIVES) {
            if (!tested.contains(alt) && !alt.equals(current)) return alt;
        }
        return null;
    }

    /** Human-readable journal payload for an improvement (or baseline retention). */
    public static Map<String, Object> journalSummary(Playbook base, Decision decision) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("playbook", base.id());
        m.put("improved", decision.improved());
        m.put("reason", decision.reason());
        m.put("yieldPerMinuteBefore", base.yieldPerMinute());
        m.put("yieldPerMinuteAfter", decision.best().yieldPerMinute());
        m.put("completionSecondsBefore", base.completionTimeSeconds());
        m.put("completionSecondsAfter", decision.best().completionTimeSeconds());
        m.put("safetyOverride", decision.safetyOverride());
        m.put("nextAlternative", decision.nextAlternative() == null ? "" : decision.nextAlternative());
        return Map.copyOf(m);
    }

    private static double score(Playbook p) {
        return p.yieldPerMinute() + 0.1 * p.xpPerMinute() - 0.01 * p.completionTimeSeconds();
    }
}
