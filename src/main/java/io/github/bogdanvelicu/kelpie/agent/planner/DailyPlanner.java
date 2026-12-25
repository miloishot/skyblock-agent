package io.github.bogdanvelicu.kelpie.agent.planner;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * Pure daily planner: envelope based on mood/fatigue first, scores feasible candidates, then makes a seeded weighted
 * choice among the top three (not pure argmax). A small secondary may be added only within remaining time/budget.
 * No network, model, clock or input side effects; callers decide whether to start the returned plan.
 */
public final class DailyPlanner {
    private DailyPlanner() {
    }

    public static SessionPlan plan(long seed, DriveModel mood, List<UtilityScorer.Candidate> candidates,
                                   Set<String> satisfiedPrerequisites, double availableBudgetUsd,
                                   int requestedMaxMinutes, int failuresSoFar) {
        if (mood == null || candidates == null) throw new IllegalArgumentException("mood and candidates required");
        if (!Double.isFinite(availableBudgetUsd) || availableBudgetUsd < 0) throw new IllegalArgumentException("budget must be finite/non-negative");
        ActivityEnvelope.Envelope envelope = ActivityEnvelope.forSession(seed, mood, requestedMaxMinutes, failuresSoFar);
        List<UtilityScorer.Scored> ranking = new ArrayList<>();
        for (UtilityScorer.Candidate c : candidates) {
            ranking.add(UtilityScorer.score(c, mood, satisfiedPrerequisites, availableBudgetUsd, envelope.maxDurationMinutes()));
        }
        ranking.sort(Comparator.comparingDouble(UtilityScorer.Scored::utility).reversed()
                .thenComparing(s -> s.candidate().id()));
        List<UtilityScorer.Scored> feasible = ranking.stream().filter(s -> s.utility() > 0).toList();
        if (feasible.isEmpty()) {
            return new SessionPlan("", List.of(), envelope.maxDurationMinutes(), 0, 0, availableBudgetUsd, envelope,
                    "No feasible candidate fits current prerequisites, budget, risk and duration envelope.",
                    "n/a", "Do not start; revisit prerequisites/resources or ask the user.", ranking);
        }
        SplittableRandom rng = new SplittableRandom(seed ^ 0xA54FF53A5F1D36F1L);
        List<UtilityScorer.Scored> top = feasible.subList(0, Math.min(3, feasible.size()));
        UtilityScorer.Scored primary = weighted(top, rng);
        double remainingBudget = availableBudgetUsd - primary.candidate().expectedCostUsd();
        double remainingTime = envelope.maxDurationMinutes() - primary.candidate().expectedDurationMinutes();
        List<String> secondaries = new ArrayList<>();
        double totalDuration = primary.candidate().expectedDurationMinutes();
        double totalCost = primary.candidate().expectedCostUsd();
        List<UtilityScorer.Scored> smallSecondary = feasible.stream()
                .filter(s -> s.candidate() != primary.candidate())
                .filter(s -> s.candidate().expectedDurationMinutes() <= Math.min(20.0, remainingTime + 1e-9))
                .filter(s -> s.candidate().expectedCostUsd() <= remainingBudget + 1e-9).toList();
        if (!smallSecondary.isEmpty()) {
            UtilityScorer.Scored secondary = weighted(smallSecondary.subList(0, Math.min(2, smallSecondary.size())), rng);
            if (secondary.utility() >= primary.utility() * 0.25) {
                secondaries.add(secondary.candidate().id());
                totalDuration += secondary.candidate().expectedDurationMinutes();
                totalCost += secondary.candidate().expectedCostUsd();
            }
        }
        String why = whyToday(primary, mood, envelope, feasible.size(), top.size());
        String success = primary.candidate().id() + ": verify the intended outcome and record it; stop when the goal or envelope is complete.";
        String stop = "Stop on safety incident, user request, budget/time cap, or repeated failure (failures so far "
                + failuresSoFar + "; do not start without explicit user action).";
        return new SessionPlan(primary.candidate().id(), secondaries, envelope.maxDurationMinutes(), totalDuration, totalCost,
                availableBudgetUsd, envelope, why, success, stop, ranking);
    }

    private static UtilityScorer.Scored weighted(List<UtilityScorer.Scored> options, SplittableRandom rng) {
        double total = 0;
        for (UtilityScorer.Scored s : options) total += s.utility();
        double roll = rng.nextDouble() * total;
        for (UtilityScorer.Scored s : options) {
            roll -= s.utility();
            if (roll <= 0) return s;
        }
        return options.get(options.size() - 1);
    }

    private static String whyToday(UtilityScorer.Scored p, DriveModel mood, ActivityEnvelope.Envelope env,
                                   int feasibleCount, int topCount) {
        String drives = p.candidate().affinities().entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .limit(2)
                .map(e -> e.getKey() + "(affinity " + String.format(Locale.ROOT, "%.2f", e.getValue()) + ", mood "
                        + String.format(Locale.ROOT, "%.2f", mood.level(e.getKey())) + ")")
                .reduce((a, b) -> a + ", " + b).orElse("no specific affinity");
        return String.format(Locale.ROOT,
                "Today: %s — utility %.3f (drive %.3f, novelty %.3f, risk %.3f, energy %.3f). Drives: %s. "
                        + "Seeded weighted pick among top %d of %d feasible; energy %.2f, fatigue %.2f, envelope %d min.",
                p.candidate().id(), p.utility(), p.driveSatisfaction(), p.novelty(), p.riskFactor(), p.energyFactor(), drives,
                topCount, feasibleCount, mood.level(DriveModel.Drive.ENERGY), env.fatigue(), env.maxDurationMinutes());
    }
}
