package io.github.bogdanvelicu.kelpie.agent.routines;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure single-active-routine state machine (test harness/framework). It enforces precheck, bounded action budget,
 * verification before success, one active routine at a time, stop/world-change cleanup and no stepping after terminal.
 * No Minecraft/input access lives here; AgentRoutineModule delegates to it.
 */
public final class RoutineSession {
    public enum State { IDLE, RUNNING, COMPLETED, FAILED, STOPPED, REJECTED }

    public record Outcome(State state, String routineId, String goalId, String reason, int actionsUsed, long elapsedMs,
                          int ticks) {
        public boolean success() { return state == State.COMPLETED; }
        public boolean terminal() { return state != State.IDLE && state != State.RUNNING; }
    }

    public interface Listener {
        void onOutcome(Outcome outcome);
    }

    private final Listener listener;
    private Routine routine;
    private TaskContext context;
    private State state = State.IDLE;
    private String reason = "";
    private final List<String> trace = new ArrayList<>();

    public RoutineSession() { this(null); }
    public RoutineSession(Listener listener) { this.listener = listener; }

    /** Candidate registry lookup + precheck; refuses a second start while RUNNING or unknown/unimplemented routine. */
    public synchronized boolean start(String routineId, RoutineRegistry registry, String goalId, int actionBudget,
                                      double budgetRemainingUsd) {
        if (state == State.RUNNING) return false;
        if (registry == null || goalId == null || goalId.isBlank()) return reject(routineId, goalId, "unknown_goal");
        Routine candidate = registry.find(routineId).orElse(null);
        if (candidate == null || !candidate.implemented()) return reject(routineId, goalId, "unknown_routine");
        if (!candidate.goalId().equals(goalId)) return reject(routineId, goalId, "goal_mismatch");
        TaskContext initial = TaskContext.initial(candidate.id(), goalId, Math.max(1, actionBudget), budgetRemainingUsd);
        Routine.Precondition precondition = candidate.precheck(initial);
        if (precondition == null || !precondition.ok()) {
            reject(routineId, goalId, precondition == null ? "precondition_unknown" : precondition.reason());
            return false;
        }
        routine = candidate;
        context = initial;
        state = State.RUNNING;
        reason = "started";
        trace.add("START " + routineId + " goal=" + goalId + " budget=" + initial.actionBudget());
        return true;
    }

    private boolean reject(String routineId, String goalId, String why) {
        state = State.REJECTED;
        reason = why;
        trace.add("REJECT " + routineId + " goal=" + goalId + " reason=" + why);
        return false;
    }

    /** Advance one tick with elapsed delta. Terminal sessions never call the routine again. */
    public synchronized Outcome tick(long elapsedDeltaMs) {
        if (state != State.RUNNING || routine == null || context == null) return outcome();
        if (context.worldChanged() || context.stopRequested()) return finish(State.STOPPED, "stop_requested", true);
        if (context.actionsExhausted()) return finish(State.STOPPED, "budget_exhausted", true);
        ActionDecision decision;
        try {
            decision = routine.step(context);
        } catch (RuntimeException e) {
            return finish(State.FAILED, "routine_exception:" + e.getClass().getSimpleName(), true);
        }
        if (decision == null) return finish(State.FAILED, "null_decision", true);
        trace.add("tick=" + context.tick() + " " + decision.kind() + " " + decision.reason());
        switch (decision.kind()) {
            case WAIT -> {
                context = context.advance(0, elapsedDeltaMs);
                return outcome();
            }
            case ACT -> {
                context = context.advance(1, elapsedDeltaMs);
                if (context.actionsExhausted()) return finish(State.STOPPED, "budget_exhausted", true);
                return outcome();
            }
            case VERIFY, FINISH -> {
                boolean ok;
                try {
                    ok = routine.verify(context);
                } catch (RuntimeException e) {
                    return finish(State.FAILED, "verify_exception:" + e.getClass().getSimpleName(), true);
                }
                context = context.advance(0, elapsedDeltaMs);
                return ok ? finish(State.COMPLETED, decision.reason().isBlank() ? "verified" : decision.reason(), true)
                        : finish(State.FAILED, "verification_failed", true);
            }
            case FAIL -> {
                context = context.advance(0, elapsedDeltaMs);
                return finish(State.FAILED, decision.reason().isBlank() ? "routine_failed" : decision.reason(), true);
            }
            case STOP -> {
                context = context.advance(0, elapsedDeltaMs);
                return finish(State.STOPPED, decision.reason().isBlank() ? "routine_stopped" : decision.reason(), true);
            }
        }
        return outcome();
    }

    /** External stop (disable/F10/world change); idempotent for terminal sessions. */
    public synchronized Outcome stop(String why) {
        if (state != State.RUNNING) return outcome();
        return finish(State.STOPPED, why == null ? "stopped" : why, true);
    }

    public synchronized Outcome worldChanged() {
        if (state != State.RUNNING) return outcome();
        context = context.worldChangedFlag();
        return finish(State.STOPPED, "world_changed", true);
    }

    private Outcome finish(State terminal, String why, boolean cleanup) {
        state = terminal;
        reason = why;
        if (cleanup && routine != null) {
            try {
                routine.cleanup(context, why);
            } catch (RuntimeException ignored) {
            }
        }
        Outcome out = outcome();
        trace.add("END " + terminal + " " + why + " actions=" + out.actionsUsed() + " ticks=" + out.ticks());
        if (listener != null) listener.onOutcome(out);
        return out;
    }

    public synchronized State state() { return state; }
    public synchronized TaskContext context() { return context; }
    public synchronized List<String> trace() { return List.copyOf(trace); }

    public synchronized Outcome outcome() {
        return new Outcome(state, routine == null ? "" : routine.id(), context == null ? "" : context.goalId(), reason,
                context == null ? 0 : context.actionsUsed(), context == null ? 0 : context.elapsedMs(),
                context == null ? 0 : context.tick());
    }
}
