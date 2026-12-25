package io.github.bogdanvelicu.kelpie.agent.planner;

import java.util.Map;
import java.util.Set;

/**
 * Transparent utility score for one candidate goal:
 * expected drive satisfaction × feasibility/risk × novelty/diminishing return × energy/user priority.
 * Infeasible (unmet prerequisite, over duration/budget, excessive risk) candidates score zero.
 */
public final class UtilityScorer {
    public static final double DEFAULT_MAX_RISK = 0.75;

    private UtilityScorer() {
    }

    public record Candidate(String id, String title, Map<DriveModel.Drive, Double> affinities, Set<String> prerequisites,
                            double expectedDurationMinutes, double expectedCostUsd, double risk, int recentRepetitions,
                            double lastOutcomeScore, double userPriority) {
        public Candidate {
            if (id == null || id.isBlank() || title == null || title.isBlank()) throw new IllegalArgumentException("id/title required");
            affinities = affinities == null ? Map.of() : Map.copyOf(affinities);
            prerequisites = prerequisites == null ? Set.of() : Set.copyOf(prerequisites);
            if (!(expectedDurationMinutes > 0) || !Double.isFinite(expectedDurationMinutes)) throw new IllegalArgumentException("duration invalid");
            if (!Double.isFinite(expectedCostUsd) || expectedCostUsd < 0) throw new IllegalArgumentException("cost invalid");
            if (!Double.isFinite(risk) || risk < 0 || risk > 1) throw new IllegalArgumentException("risk must be in [0,1]");
            if (recentRepetitions < 0) throw new IllegalArgumentException("repetitions must be >= 0");
            if (!Double.isFinite(lastOutcomeScore) || lastOutcomeScore < -1 || lastOutcomeScore > 1) throw new IllegalArgumentException("outcome must be in [-1,1]");
            if (!(userPriority > 0) || !Double.isFinite(userPriority)) throw new IllegalArgumentException("priority must be positive");
        }
    }

    public record Scored(Candidate candidate, double utility, double driveSatisfaction, double novelty, double riskFactor,
                         double energyFactor, String reason) {
    }

    public static Scored score(Candidate c, DriveModel mood, Set<String> satisfiedPrerequisites, double availableBudgetUsd,
                               double maxDurationMinutes) {
        return score(c, mood, satisfiedPrerequisites, availableBudgetUsd, maxDurationMinutes, DEFAULT_MAX_RISK);
    }

    public static Scored score(Candidate c, DriveModel mood, Set<String> satisfiedPrerequisites, double availableBudgetUsd,
                               double maxDurationMinutes, double maxRisk) {
        if (mood == null) throw new IllegalArgumentException("mood required");
        Set<String> met = satisfiedPrerequisites == null ? Set.of() : satisfiedPrerequisites;
        boolean prereqsMet = met.containsAll(c.prerequisites());
        boolean fitsTime = c.expectedDurationMinutes() <= maxDurationMinutes + 1e-9;
        boolean fitsBudget = c.expectedCostUsd() <= availableBudgetUsd + 1e-9;
        boolean acceptableRisk = c.risk() <= maxRisk + 1e-9;
        double riskFactor = c.risk() <= maxRisk + 1e-9 ? 1.0 - c.risk() * 0.7 : 0.0;
        double satisfaction = 0;
        double affinitySum = 0;
        for (Map.Entry<DriveModel.Drive, Double> e : c.affinities().entrySet()) {
            double a = clamp(e.getValue(), 0, 1);
            satisfaction += mood.level(e.getKey()) * a;
            affinitySum += a;
        }
        satisfaction = affinitySum > 0 ? satisfaction / affinitySum : 0.25;
        double novelty = 1.0 / (1.0 + Math.max(0, c.recentRepetitions() - 1) * 0.45);
        double outcomeFactor = clamp(1.0 + 0.30 * c.lastOutcomeScore(), 0.65, 1.10);
        double energy = 0.55 + 0.45 * mood.level(DriveModel.Drive.ENERGY);
        double feasible = prereqsMet && fitsTime && fitsBudget && acceptableRisk ? 1.0 : 0.0;
        double utility = feasible * satisfaction * riskFactor * novelty * outcomeFactor * energy * c.userPriority();
        StringBuilder why = new StringBuilder();
        if (!prereqsMet) why.append("unmet_prerequisite ");
        if (!fitsTime) why.append("over_duration ");
        if (!fitsBudget) why.append("over_budget ");
        if (!acceptableRisk) why.append("over_risk ");
        if (why.isEmpty()) {
            why.append(String.format(java.util.Locale.ROOT,
                    "drive=%.3f risk=%.3f novelty=%.3f energy=%.3f priority=%.2f", satisfaction, riskFactor, novelty, energy, c.userPriority()));
        }
        return new Scored(c, utility, satisfaction, novelty, riskFactor, energy, why.toString().trim());
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
