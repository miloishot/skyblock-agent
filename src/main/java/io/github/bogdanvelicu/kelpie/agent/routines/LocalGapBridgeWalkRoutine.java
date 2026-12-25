package io.github.bogdanvelicu.kelpie.agent.routines;

import io.github.bogdanvelicu.kelpie.agent.core.Severity;
import io.github.bogdanvelicu.kelpie.agent.SkyAgentModule;
import io.github.bogdanvelicu.kelpie.agent.core.RunState;
import io.github.bogdanvelicu.kelpie.agent.core.StopCode;
import io.github.bogdanvelicu.kelpie.module.ModuleManager;
import io.github.bogdanvelicu.kelpie.util.input.InputManager;
import io.github.bogdanvelicu.kelpie.agent.menu.MinecraftMenuAccess;
import io.github.bogdanvelicu.kelpie.agent.menu.MenuActionSelector;
import io.github.bogdanvelicu.kelpie.agent.world.MinecraftNpcAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Dev-only verified routine adapter for manual routine-module start on the isolated local Swofty world.
 * Delegates movement/bridging/crossing to SkyAgentModule's bounded gap fallback and verifies final position/no inputs.
 */
public final class LocalGapBridgeWalkRoutine implements Routine {
    public static final String ID = "local_gap_bridge_walk";
    public static final String GOAL = "gap_walk_local_9_100_32";
    private static final BlockPos LOCAL_TARGET = new BlockPos(9, 100, 32);
    private boolean started;
    private int phase, waitTicks;
    private boolean jerryOpened, patchNotesOpened, closed;
    public String id() { return ID; }
    public String goalId() { return GOAL; }
    public boolean implemented() { return true; }
    public Precondition precheck(TaskContext context) {
        SkyAgentModule module = ModuleManager.get(SkyAgentModule.class);
        Minecraft mc = Minecraft.getInstance();
        if (module == null || mc.player == null) return Precondition.blocked("missing_module_or_player");
        if (module.controller().state() != RunState.IDLE) return Precondition.blocked("agent_not_idle");
        started = false;
        phase = 0; waitTicks = 0; jerryOpened = false; patchNotesOpened = false; closed = false;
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
        Minecraft mc = Minecraft.getInstance();
        RunState s = module.controller().state();
        if (phase == 0) {
            if (s == RunState.RUNNING || s == RunState.SCANNING || s == RunState.PLANNING) return ActionDecision.waitFor("gap_bridge_walk_running");
            if (s != RunState.IDLE) return ActionDecision.fail("agent_stopped_" + s);
            if (mc.player == null || !mc.player.blockPosition().equals(LOCAL_TARGET)) return ActionDecision.fail("gap_target_not_reached");
            int id = MinecraftNpcAccess.interactNearest(mc, new Vec3(9.5, 100, 33.5), 4.0);
            if (id < 0) return ActionDecision.fail("jerry_missing");
            io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent routine] gap target reached; interacting Jerry entityId={}", id);
            phase = 1; waitTicks = 0;
            return ActionDecision.act("interact_jerry");
        }
        String title = mc.gui.screen() instanceof AbstractContainerScreen<?> cs ? cs.getTitle().getString() : "";
        if (phase == 1) {
            waitTicks++;
            if (title.equalsIgnoreCase("Jerry The Assistant")) { jerryOpened = true; phase = 2; return ActionDecision.act("jerry_open"); }
            if (waitTicks > 40) return ActionDecision.fail("jerry_menu_not_open");
            return ActionDecision.waitFor("waiting_jerry");
        }
        if (phase == 2) {
            MenuActionSelector.Decision d = MinecraftMenuAccess.clickVerifiedSlot(mc, "Jerry The Assistant", 11, "Patch Notes");
            io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent routine] verified click allowed={} slot={} reason={}", d.allowed(), d.slot(), d.reason());
            if (!d.allowed()) return ActionDecision.fail("menu_selector_rejected:" + d.reason());
            phase = 3; waitTicks = 0;
            return ActionDecision.act("click_patch_notes");
        }
        if (phase == 3) {
            waitTicks++;
            if (title.equalsIgnoreCase("Patch Notes")) { patchNotesOpened = true; if (mc.player != null) mc.player.closeContainer(); phase = 4; waitTicks = 0; return ActionDecision.act("close_patch_notes"); }
            if (waitTicks > 40) return ActionDecision.fail("patch_notes_not_open");
            return ActionDecision.waitFor("waiting_patch_notes");
        }
        if (phase == 4) {
            if (!(mc.gui.screen() instanceof AbstractContainerScreen<?>)) {
                closed = true;
                return ActionDecision.verify("patch_notes_verified_and_closed");
            }
            if (++waitTicks > 20) return ActionDecision.fail("menu_did_not_close");
            return ActionDecision.waitFor("waiting_menu_close");
        }
        return ActionDecision.fail("invalid_phase");
    }
    public boolean verify(TaskContext context) {
        Minecraft mc = Minecraft.getInstance();
        SkyAgentModule module = ModuleManager.get(SkyAgentModule.class);
        return phase == 4 && closed && jerryOpened && patchNotesOpened && module != null && module.controller().state() == RunState.IDLE
                && mc.player != null && mc.player.blockPosition().equals(LOCAL_TARGET) && InputManager.heldSummary().isEmpty();
    }
    public void cleanup(TaskContext context, String reason) {
        SkyAgentModule module = ModuleManager.get(SkyAgentModule.class);
        if (module != null && module.controller().state() == RunState.RUNNING)
            module.emergencyStop(StopCode.ROUTINE_FAILED, Severity.WARNING, "routine cleanup: " + reason);
        started = false;
        phase = 0; waitTicks = 0;
    }
}
