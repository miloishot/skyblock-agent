package io.github.bogdanvelicu.kelpie.agent.planner;

import java.util.List;

/** One bounded session plan. It requires an explicit user start and never grants background/unattended scheduling. */
public record SessionPlan(String primaryGoalId, List<String> secondaryGoalIds, int maxDurationMinutes,
                          double totalDurationMinutes, double plannedCostUsd, double availableBudgetUsd,
                          ActivityEnvelope.Envelope envelope, String whyToday, String successCondition, String stopCondition,
                          List<UtilityScorer.Scored> ranking) {
    public SessionPlan {
        secondaryGoalIds = List.copyOf(secondaryGoalIds);
        ranking = List.copyOf(ranking);
    }

    public boolean empty() {
        return primaryGoalId.isBlank();
    }
}
