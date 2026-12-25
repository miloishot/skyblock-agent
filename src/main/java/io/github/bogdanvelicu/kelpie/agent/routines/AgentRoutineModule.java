package io.github.bogdanvelicu.kelpie.agent.routines;

import io.github.bogdanvelicu.kelpie.agent.SkyAgentAddon;
import io.github.bogdanvelicu.kelpie.agent.memory.SessionJournal;
import io.github.bogdanvelicu.kelpie.module.Category;
import io.github.bogdanvelicu.kelpie.module.Module;
import io.github.bogdanvelicu.kelpie.util.input.InputManager;

import java.time.Instant;
import java.util.Map;

/**
 * Kelpie module shell for owned routines. It is default-off and never auto-starts: a caller must explicitly invoke
 * {@link #startRoutine} (manual key/command future wiring). Only routines in its verified {@link RoutineRegistry} can
 * run; one active routine at a time; disable calls cleanup/releases owned inputs.
 */
public final class AgentRoutineModule extends Module {
    private final RoutineRegistry registry = new RoutineRegistry();
    private final RoutineSession session = new RoutineSession(outcome -> onOutcome(outcome));
    private String activity = "Idle — manual start only";

    public AgentRoutineModule() {
        super("SkyAgent Routines", Category.MISC,
                "SkyAgent owned routines: verified allow-list, explicit manual start, bounded action budget. Starts disarmed.");
        if (Boolean.getBoolean("skyagent.smoke")) {
            registry.register(new LocalGapBridgeWalkRoutine());
            registry.register(new LocalTreeHarvestRoutine());
        }
    }

    @Override public boolean restoresOnLaunch() { return false; }
    @Override public boolean startsOn() { return false; }
    @Override public boolean hasControl() { return isEnabled() && session.state() == RoutineSession.State.RUNNING; }

    public RoutineRegistry registry() { return registry; }
    public RoutineSession session() { return session; }
    public String activity() { return activity; }

    /** Manual start entry point. Must be invoked by an explicit user action after this module is enabled. */
    public boolean startRoutine(String routineId, String goalId, int actionBudget, double budgetRemainingUsd) {
        if (!isEnabled()) return false;
        boolean ok = session.start(routineId, registry, goalId, actionBudget, budgetRemainingUsd);
        if (ok) activity = "Running " + routineId;
        return ok;
    }

    @Override
    protected void onEnable() {
        activity = "Idle — manual start only";
    }

    @Override
    protected void onDisable() {
        session.stop("module_disabled");
        InputManager.releaseAll(this);
        activity = "Idle — disabled";
    }

    @Override
    public void onTick() {
        if (session.state() != RoutineSession.State.RUNNING) return;
        RoutineSession.Outcome o = session.tick(50L);
        if (o.terminal()) activity = "Done: " + o.state() + " — " + o.reason();
    }

    private void onOutcome(RoutineSession.Outcome o) {
        io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent routine] outcome state={} routine={} goal={} reason={} actions={} ticks={}",
                o.state(), o.routineId(), o.goalId(), o.reason(), o.actionsUsed(), o.ticks());
        SessionJournal journal = SkyAgentAddon.journal();
        if (journal != null) {
            journal.action(Instant.now(), "routine " + o.state().name().toLowerCase(java.util.Locale.ROOT) + ": " + o.reason(),
                    Map.of("routine", o.routineId().isBlank() ? "unknown" : o.routineId(), "goal", o.goalId().isBlank() ? "unknown" : o.goalId(),
                            "actions", o.actionsUsed(), "ticks", o.ticks()));
        }
        InputManager.releaseAll(this);
    }
}
