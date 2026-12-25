package io.github.bogdanvelicu.kelpie.agent.routines;

/** Immutable per-tick routine context; the executor produces the next copy. */
public record TaskContext(String routineId, String goalId, int tick, int actionsUsed, int actionBudget, long elapsedMs,
                          int planRevision, boolean stopRequested, boolean worldChanged, double budgetRemainingUsd) {
    public TaskContext {
        if (routineId == null || routineId.isBlank() || goalId == null || goalId.isBlank()) throw new IllegalArgumentException("routineId/goalId required");
        if (tick < 0 || actionsUsed < 0 || actionBudget < 1) throw new IllegalArgumentException("invalid counters");
        if (elapsedMs < 0 || planRevision < 0) throw new IllegalArgumentException("elapsed/revision invalid");
        if (!Double.isFinite(budgetRemainingUsd)) throw new IllegalArgumentException("budget invalid");
    }

    public static TaskContext initial(String routineId, String goalId, int actionBudget, double budgetRemainingUsd) {
        return new TaskContext(routineId, goalId, 0, 0, actionBudget, 0, 0, false, false, budgetRemainingUsd);
    }

    public TaskContext advance(int actionDelta, long elapsedDeltaMs) {
        return new TaskContext(routineId, goalId, tick + 1, actionsUsed + actionDelta, actionBudget,
                elapsedMs + Math.max(0, elapsedDeltaMs), planRevision, stopRequested, worldChanged, budgetRemainingUsd);
    }

    public TaskContext stopping() {
        return new TaskContext(routineId, goalId, tick, actionsUsed, actionBudget, elapsedMs, planRevision, true, worldChanged, budgetRemainingUsd);
    }

    public TaskContext worldChangedFlag() {
        return new TaskContext(routineId, goalId, tick, actionsUsed, actionBudget, elapsedMs, planRevision, stopRequested, true, budgetRemainingUsd);
    }

    public boolean actionsExhausted() {
        return actionsUsed >= actionBudget;
    }
}
