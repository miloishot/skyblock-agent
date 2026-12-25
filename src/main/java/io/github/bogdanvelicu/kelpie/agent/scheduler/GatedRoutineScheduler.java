package io.github.bogdanvelicu.kelpie.agent.scheduler;

/**
 * Explicitly armed, one-shot scheduler consumer. It never arms itself and never starts a timer. Caller ticks it with
 * current time/context; once armed, the first tick whose gates pass commits the run counters, disarms, and asks the
 * starter to begin exactly one routine. Any denied tick leaves it armed (until caller disarms) and changes no counters.
 */
public final class GatedRoutineScheduler {
    public interface Starter { boolean start(String routineId, String goalId, int budget); }
    public record Plan(String routineId, String goalId, GatedScheduler.Window window, int budget, int maxRunsPerDay,
                       double dailyCapUsd, double monthlyCapUsd, double estimatedRunCostUsd) { }
    private Plan plan; // non-null means explicitly armed
    public synchronized boolean arm(Plan p) {
        if (plan != null || p == null || p.routineId() == null || p.routineId().isBlank() || p.goalId() == null || p.goalId().isBlank()
                || p.window() == null || p.budget() < 1 || p.maxRunsPerDay() < 1 || p.dailyCapUsd() < 0 || p.monthlyCapUsd() < 0
                || !Double.isFinite(p.dailyCapUsd()) || !Double.isFinite(p.monthlyCapUsd()) || !Double.isFinite(p.estimatedRunCostUsd()) || p.estimatedRunCostUsd() < 0) return false;
        plan = p; return true;
    }
    public synchronized void disarm() { plan = null; }
    public synchronized boolean isArmed() { return plan != null; }
    public synchronized GatedScheduler.Decision tick(long epochMs, boolean privateOrGarden, ScheduleGateService gate, Starter starter) {
        if (plan == null) return new GatedScheduler.Decision(false, "scheduler_not_armed");
        if (gate == null || starter == null) return new GatedScheduler.Decision(false, "missing_gate_or_starter");
        Plan p = plan;
        GatedScheduler.Decision d = gate.evaluate(epochMs, p.window(), privateOrGarden, p.maxRunsPerDay(), p.dailyCapUsd(), p.monthlyCapUsd(), p.estimatedRunCostUsd());
        if (!d.allowed()) return d;
        if (!gate.commitRunStart(epochMs, p.window(), privateOrGarden, p.maxRunsPerDay(), p.dailyCapUsd(), p.monthlyCapUsd(), p.estimatedRunCostUsd()))
            return new GatedScheduler.Decision(false, "gate_commit_failed");
        plan = null; // one-shot: disarm before invoking caller code, never retry automatically
        boolean started;
        try { started = starter.start(p.routineId(), p.goalId(), p.budget()); }
        catch (RuntimeException e) { return new GatedScheduler.Decision(false, "starter_exception_" + e.getClass().getSimpleName()); }
        return started ? new GatedScheduler.Decision(true, "gate_committed_and_routine_started")
                : new GatedScheduler.Decision(false, "starter_rejected_after_gate_commit_run_counted_never_retried");
    }
}
