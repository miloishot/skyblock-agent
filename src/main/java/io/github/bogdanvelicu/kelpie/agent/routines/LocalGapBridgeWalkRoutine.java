package io.github.bogdanvelicu.kelpie.agent.routines;

import io.github.bogdanvelicu.kelpie.agent.core.Severity;
import io.github.bogdanvelicu.kelpie.agent.SkyAgentModule;
import io.github.bogdanvelicu.kelpie.agent.core.RunState;
import io.github.bogdanvelicu.kelpie.agent.core.StopCode;
import io.github.bogdanvelicu.kelpie.module.ModuleManager;
import io.github.bogdanvelicu.kelpie.util.input.InputManager;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * Dev-only verified routine adapter for manual routine-module start on the isolated local Swofty world.
 * Delegates movement/bridging/crossing to SkyAgentModule's bounded gap fallback and verifies final position/no inputs.
 */
public final class LocalGapBridgeWalkRoutine implements Routine {
    private static final BlockPos LOCAL_TARGET = new BlockPos(9, 100, 32);
    private boolean started;
    public String id() { return "local_gap_bridge_walk"; }
    public String goalId() { return "gap_walk_local_9_100_32"; }
    public boolean implemented() { return true; }
    public Precondition precheck(TaskContext context) {
        SkyAgentModule module = ModuleManager.get(SkyAgentModule.class);
        Minecraft mc = Minecraft.getInstance();
        if (module == null || mc.player == null) return Precondition.blocked("missing_module_or_player");
        if (module.controller().state() != RunState.IDLE) return Precondition.blocked("agent_not_idle");
        started = false;
        return Precondition.ready();
    }
    public ActionDecision step(TaskContext context) {
        SkyAgentModule module = ModuleManager.get(SkyAgentModule.class);
        if (module == null) return ActionDecision.fail("missing_module");
        if (!started) {
            started = true;
            boolean ok = module.startAutoGapBridgeWalkForSmoke(LOCAL_TARGET);
            return ok ? ActionDecision.act("started_gap_bridge_walk") : ActionDecision.fail("start_rejected");
        }
        RunState s = module.controller().state();
        if (s == RunState.RUNNING || s == RunState.SCANNING || s == RunState.PLANNING) return ActionDecision.waitFor("gap_bridge_walk_running");
        if (s == RunState.IDLE) return ActionDecision.verify("arrived_idle");
        return ActionDecision.fail("agent_stopped_" + s);
    }
    public boolean verify(TaskContext context) {
        Minecraft mc = Minecraft.getInstance();
        SkyAgentModule module = ModuleManager.get(SkyAgentModule.class);
        return module != null && module.controller().state() == RunState.IDLE && mc.player != null
                && mc.player.blockPosition().equals(LOCAL_TARGET) && InputManager.heldSummary().isEmpty();
    }
    public void cleanup(TaskContext context, String reason) {
        SkyAgentModule module = ModuleManager.get(SkyAgentModule.class);
        if (module != null && module.controller().state() == RunState.RUNNING)
            module.emergencyStop(StopCode.ROUTINE_FAILED, Severity.WARNING, "routine cleanup: " + reason);
        started = false;
    }
}
