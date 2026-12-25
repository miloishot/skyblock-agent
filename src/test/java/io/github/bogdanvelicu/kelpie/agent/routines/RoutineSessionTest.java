package io.github.bogdanvelicu.kelpie.agent.routines;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoutineSessionTest {
    private static final class Dummy implements Routine {
        final String id;
        final String goal;
        final boolean implemented;
        final List<ActionDecision.Kind> script;
        final boolean verifyOk;
        final boolean preOk;
        final boolean throwsOnStep;
        int prechecks, steps, verifies, cleanups;
        String lastCleanup = "";

        Dummy(String id, String goal, boolean implemented, List<ActionDecision.Kind> script, boolean verifyOk, boolean preOk, boolean throwsOnStep) {
            this.id = id; this.goal = goal; this.implemented = implemented; this.script = script;
            this.verifyOk = verifyOk; this.preOk = preOk; this.throwsOnStep = throwsOnStep;
        }

        @Override public String id() { return id; }
        @Override public String goalId() { return goal; }
        @Override public boolean implemented() { return implemented; }
        @Override public Precondition precheck(TaskContext c) {
            prechecks++;
            return preOk ? Precondition.ready() : Precondition.blocked("needs_tool");
        }
        @Override public ActionDecision step(TaskContext c) {
            steps++;
            if (throwsOnStep) throw new IllegalStateException("boom");
            ActionDecision.Kind k = script.get(Math.min(steps - 1, script.size() - 1));
            return new ActionDecision(k, "step-" + steps);
        }
        @Override public boolean verify(TaskContext c) { verifies++; return verifyOk; }
        @Override public void cleanup(TaskContext c, String reason) { cleanups++; lastCleanup = reason; }
    }

    private static Dummy dummy(String id, String goal, List<ActionDecision.Kind> script, boolean verifyOk) {
        return new Dummy(id, goal, true, script, verifyOk, true, false);
    }

    @Test
    void preconditionPlanStepVerifyFinishTransitionsAndCompletionOutcome() {
        Dummy d = dummy("walk", "visit_barn", List.of(ActionDecision.Kind.WAIT, ActionDecision.Kind.ACT,
                ActionDecision.Kind.ACT, ActionDecision.Kind.VERIFY), true);
        RoutineRegistry reg = new RoutineRegistry();
        assertTrue(reg.register(d));
        List<RoutineSession.Outcome> outcomes = new ArrayList<>();
        RoutineSession s = new RoutineSession(outcomes::add);
        assertTrue(s.start("walk", reg, "visit_barn", 10, 5.0));
        assertEquals(RoutineSession.State.RUNNING, s.state());
        assertEquals(1, d.prechecks);
        assertEquals("started", s.outcome().reason());
        s.tick(50); // WAIT
        assertEquals(0, s.context().actionsUsed());
        s.tick(50); // ACT
        assertEquals(1, s.context().actionsUsed());
        s.tick(50); // ACT
        assertEquals(2, s.context().actionsUsed());
        s.tick(50); // VERIFY -> complete
        RoutineSession.Outcome out = s.outcome();
        assertTrue(out.success());
        assertEquals(RoutineSession.State.COMPLETED, out.state());
        assertEquals("step-4", out.reason());
        assertEquals(2, out.actionsUsed());
        assertEquals(4, out.ticks());
        assertEquals(200, out.elapsedMs());
        assertEquals(1, d.verifies);
        assertEquals(1, d.cleanups);
        assertEquals(1, outcomes.size());
        assertTrue(outcomes.get(0).success());
        // terminal: no more step/verify/cleanup calls
        s.tick(50);
        assertEquals(4, d.steps);
        assertEquals(1, d.verifies);
        assertEquals(1, d.cleanups);
    }

    @Test
    void registryRejectsUnimplementedDuplicateBlankAndUnknownGoal() {
        RoutineRegistry reg = new RoutineRegistry();
        Dummy impl = dummy("walk", "visit_barn", List.of(ActionDecision.Kind.VERIFY), true);
        Dummy notImpl = new Dummy("walk", "visit_barn", false, List.of(), true, true, false);
        assertFalse(reg.register(notImpl), "unimplemented must not register");
        assertTrue(reg.register(impl));
        assertFalse(reg.register(dummy("walk", "visit_barn", List.of(), true)), "duplicate id rejected");
        assertFalse(reg.register(new Dummy(" ", "g", true, List.of(), true, true, false)));
        assertFalse(reg.register(new Dummy("x", "", true, List.of(), true, true, false)));
        assertTrue(reg.find("unknown").isEmpty());
        assertTrue(reg.findForGoal("no_such_goal").isEmpty());
        RoutineSession s = new RoutineSession();
        assertFalse(s.start("unknown", reg, "visit_barn", 5, 1));
        assertEquals(RoutineSession.State.REJECTED, s.state());
        assertFalse(s.start("walk", reg, "wrong_goal", 5, 1));
        assertEquals("goal_mismatch", s.outcome().reason());
        assertEquals(0, impl.steps);
    }

    @Test
    void precheckBlockedRejectsBeforeAnyStepAndCleanupNotNeeded() {
        Dummy blocked = new Dummy("needs_axe", "chop", true, List.of(ActionDecision.Kind.ACT), true, false, false);
        RoutineRegistry reg = new RoutineRegistry();
        assertTrue(reg.register(blocked));
        RoutineSession s = new RoutineSession();
        assertFalse(s.start("needs_axe", reg, "chop", 5, 1));
        assertEquals(RoutineSession.State.REJECTED, s.state());
        assertEquals("needs_tool", s.outcome().reason());
        s.tick(50);
        assertEquals(0, blocked.steps, "blocked routine must never step");
        assertEquals(0, blocked.cleanups);
    }

    @Test
    void budgetExhaustionStopsAndNoActionOccursAfterStop() {
        Dummy d = dummy("long", "farm", List.of(ActionDecision.Kind.ACT), true);
        RoutineRegistry reg = new RoutineRegistry();
        reg.register(d);
        RoutineSession s = new RoutineSession();
        assertTrue(s.start("long", reg, "farm", 2, 1));
        s.tick(50);
        assertEquals(RoutineSession.State.RUNNING, s.state());
        s.tick(50);
        assertEquals(RoutineSession.State.STOPPED, s.state());
        assertEquals("budget_exhausted", s.outcome().reason());
        assertEquals(2, s.outcome().actionsUsed());
        assertEquals(1, d.cleanups);
        s.tick(50); s.tick(50);
        assertEquals(2, d.steps, "no step after budget stop");
        assertEquals(1, d.cleanups);
    }

    @Test
    void verificationFailureAndRoutineExceptionFailClosedWithCleanup() {
        Dummy bad = dummy("badverify", "g1", List.of(ActionDecision.Kind.VERIFY), false);
        RoutineRegistry reg = new RoutineRegistry();
        reg.register(bad);
        RoutineSession s = new RoutineSession();
        s.start("badverify", reg, "g1", 5, 1);
        s.tick(50);
        assertEquals(RoutineSession.State.FAILED, s.state());
        assertEquals("verification_failed", s.outcome().reason());
        assertEquals(1, bad.cleanups);

        Dummy boom = new Dummy("boom", "g2", true, List.of(), true, true, true);
        reg.register(boom);
        RoutineSession s2 = new RoutineSession();
        s2.start("boom", reg, "g2", 5, 1);
        s2.tick(50);
        assertEquals(RoutineSession.State.FAILED, s2.state());
        assertEquals("routine_exception:IllegalStateException", s2.outcome().reason());
        assertEquals(1, boom.cleanups);
    }

    @Test
    void externalStopDisableWorldChangeCleanupAndOnlyOneActiveRoutine() {
        Dummy a = dummy("a", "goal_a", List.of(ActionDecision.Kind.ACT), true);
        Dummy b = dummy("b", "goal_b", List.of(ActionDecision.Kind.VERIFY), true);
        RoutineRegistry reg = new RoutineRegistry();
        reg.register(a); reg.register(b);
        RoutineSession s = new RoutineSession();
        assertTrue(s.start("a", reg, "goal_a", 5, 1));
        assertFalse(s.start("b", reg, "goal_b", 5, 1), "only one active routine");
        assertEquals(RoutineSession.State.RUNNING, s.state());
        s.tick(50);
        RoutineSession.Outcome stopped = s.stop("disable");
        assertEquals(RoutineSession.State.STOPPED, stopped.state());
        assertEquals("disable", stopped.reason());
        assertEquals(1, a.cleanups);
        assertEquals("disable", a.lastCleanup);
        int steps = a.steps;
        s.tick(50); s.tick(50);
        assertEquals(steps, a.steps, "no step after stop");
        assertEquals(1, a.cleanups, "cleanup idempotent");
        s.stop("again");
        assertEquals(1, a.cleanups);
        assertTrue(s.start("b", reg, "goal_b", 5, 1), "new routine allowed after terminal");
        RoutineSession.Outcome changed = s.worldChanged();
        assertEquals("world_changed", changed.reason());
        assertEquals(1, b.cleanups);
        assertEquals(RoutineSession.State.STOPPED, s.state());
        s.tick(50);
        assertEquals(0, b.steps, "world change prevents any action");
    }
}
