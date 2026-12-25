package io.github.bogdanvelicu.kelpie.agent;

import io.github.bogdanvelicu.kelpie.agent.core.AgentController;
import io.github.bogdanvelicu.kelpie.agent.core.RunState;
import io.github.bogdanvelicu.kelpie.agent.core.Severity;
import io.github.bogdanvelicu.kelpie.agent.core.StopCode;
import io.github.bogdanvelicu.kelpie.agent.core.StopReason;
import io.github.bogdanvelicu.kelpie.agent.config.AgentConfig;
import io.github.bogdanvelicu.kelpie.agent.memory.SessionJournal;
import io.github.bogdanvelicu.kelpie.config.KeybindManager;
import io.github.bogdanvelicu.kelpie.module.Category;
import io.github.bogdanvelicu.kelpie.module.Module;
import io.github.bogdanvelicu.kelpie.module.ModuleManager;
import io.github.bogdanvelicu.kelpie.setting.BooleanSetting;
import io.github.bogdanvelicu.kelpie.setting.NumberSetting;
import io.github.bogdanvelicu.kelpie.util.client.ChatUtil;
import io.github.bogdanvelicu.kelpie.util.hud.HudCanvas;
import io.github.bogdanvelicu.kelpie.util.hud.HudComponent;
import io.github.bogdanvelicu.kelpie.util.input.InputManager;
import io.github.bogdanvelicu.kelpie.util.path.Goal;
import io.github.bogdanvelicu.kelpie.util.path.PathExecutor;
import io.github.bogdanvelicu.kelpie.Kelpie;
import io.github.bogdanvelicu.kelpie.agent.movement.BridgeTickExecutor;
import io.github.bogdanvelicu.kelpie.agent.movement.MinecraftBridgeAccess;
import io.github.bogdanvelicu.kelpie.agent.movement.BridgePlanner;
import io.github.bogdanvelicu.kelpie.agent.build.BuildPlanner;
import io.github.bogdanvelicu.kelpie.agent.build.BuildTickExecutor;
import io.github.bogdanvelicu.kelpie.util.rotation.RotationManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.time.Instant;

/**
 * SkyAgent's Kelpie module shell (Task 2).
 *
 * <p>The module being enabled only arms SkyAgent: it shows the HUD and accepts a start action but performs no
 * movement until a routine is explicitly started. F10 (or the configured panic key) is a hard stop from every state:
 * it releases all owned/other held inputs, cancels our walks/rotations, disables any other controlling Kelpie
 * modules and leaves this module enabled showing STOPPED until the user toggles it off/on.
 *
 * <p>The singleplayer debug walk is a development smoke action, not an Agent routine. It walks a few blocks forward
 * through Kelpie's normal PathExecutor so the baseline can exercise owned inputs and panic release before the first
 * real routine exists. It is never started automatically.
 */
public final class SkyAgentModule extends Module {
    private static final int PANEL_X = 4;
    private static final int PANEL_Y = 132;
    private static final int PAD = 3;
    private static final int ROW_GAP = 1;
    private static final int PANEL_BG = 0x90000000;
    private static final int LABEL_COLOR = 0xFFAAAAAA;
    private static final int VALUE_COLOR = 0xFF55FF55;
    private static final int MUTED_COLOR = 0xFFCCCCCC;
    private static final int DANGER_COLOR = 0xFFFF5555;
    private static final int PAUSE_COLOR = 0xFFFFFF55;

    private final BooleanSetting showHud = bool("Show HUD", "Draw the SkyAgent status panel.", true);
    private final NumberSetting debugWalkDistance = number("Debug Walk Distance",
            "Blocks forward for the singleplayer debug walk smoke action.", 4, 2, 12, 1);

    private final AgentController controller = new AgentController();
    private PathExecutor debugWalk;
    private BuildTickExecutor autoGapBridge;
    private BuildTickExecutor smokeGeneralBuild;
    private BuildTickExecutor.Access smokeGeneralAccess;
    private String lastGeneralBuildLog = "";
    private BlockPos autoGapFinalTarget;
    private BlockPos autoGapFirst;
    private int autoGapCount, autoGapStepX, autoGapStepZ;
    private int autoGapStage;
    private int localLogPhase;
    private int localLogTicks;
    private BlockPos localLogTarget;
    private String activity = "Ready";

    public SkyAgentModule() {
        super("SkyAgent", Category.MISC,
                "SkyAgent control shell: status HUD, F10 panic stop and on-demand routines. Starts disarmed.");
    }

    /** Never restore an enabled agent state from a previous launch; enabling is always a deliberate user action. */
    @Override
    public boolean restoresOnLaunch() {
        return false;
    }

    /** Other Kelpie modules must stand down while SkyAgent scans, plans, runs or debug-walks. */
    @Override
    public boolean hasControl() {
        return isEnabled() && (controller.isActive() || debugWalk != null);
    }

    public AgentController controller() {
        return controller;
    }

    @Override
    protected void onEnable() {
        debugWalk = null;
        autoGapBridge = null;
        smokeGeneralBuild = null;
        smokeGeneralAccess = null;
        lastGeneralBuildLog = "";
        autoGapStage = 0;
        activity = "Ready";
        // Enabling after a stop is the explicit user reset for the safety latch.
        if (SkyAgentAddon.safety() != null) SkyAgentAddon.safety().userReset();
        controller.enable();
        SessionJournal journal = SkyAgentAddon.journal();
        if (journal != null) {
            journal.start(Instant.now(), "SkyAgent module enabled");
        }
    }

    @Override
    protected void onDisable() {
        debugWalk = null;
        PathExecutor.cancelAll(this);
        RotationManager.cancelAll(this);
        InputManager.releaseAll(this);
        controller.disable();
        SessionJournal journal = SkyAgentAddon.journal();
        if (journal != null) {
            journal.stop(Instant.now(), "module disabled", null, null);
        }
    }

    @Override
    public void onTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (Boolean.getBoolean("skyagent.smoke") && KeybindManager.consumeClick(SkyAgentAddon.LOCAL_ROUTINE_KEY)) {
            io.github.bogdanvelicu.kelpie.agent.routines.AgentRoutineModule routines = ModuleManager.get(io.github.bogdanvelicu.kelpie.agent.routines.AgentRoutineModule.class);
            if (routines != null) {
                if (!routines.isEnabled()) routines.setEnabled(true);
                boolean started = routines.startRoutine(io.github.bogdanvelicu.kelpie.agent.routines.LocalGapBridgeWalkRoutine.ID,
                        io.github.bogdanvelicu.kelpie.agent.routines.LocalGapBridgeWalkRoutine.GOAL, 400, 5.0);
                Kelpie.LOGGER.info("[SkyAgent routine] manual key F9 start={} (smoke local only)", started);
            }
        }
        if (Boolean.getBoolean("skyagent.smoke") && KeybindManager.consumeClick(SkyAgentAddon.LOCAL_TREE_ROUTINE_KEY)) {
            io.github.bogdanvelicu.kelpie.agent.routines.AgentRoutineModule routines = ModuleManager.get(io.github.bogdanvelicu.kelpie.agent.routines.AgentRoutineModule.class);
            if (routines != null) {
                if (!routines.isEnabled()) routines.setEnabled(true);
                boolean started = routines.startRoutine(io.github.bogdanvelicu.kelpie.agent.routines.LocalTreeHarvestRoutine.ID,
                        io.github.bogdanvelicu.kelpie.agent.routines.LocalTreeHarvestRoutine.GOAL, 600, 5.0);
                Kelpie.LOGGER.info("[SkyAgent routine] manual key F8 start={} (smoke local tree only)", started);
            }
        }
        if (player == null || mc.level == null) {
            if (controller.isActive() || controller.state() == RunState.PAUSED_NEEDS_USER) {
                emergencyStop(StopCode.DISCONNECTED, Severity.WARNING, "Left the world");
            }
            return;
        }

        // Emergency stop is checked before any other work and also while paused.
        if (KeybindManager.consumeClick(SkyAgentAddon.PANIC_KEY)) {
            emergencyStop(StopCode.PANIC_KEY, Severity.CRITICAL, "F10 panic stop");
            return;
        }

        boolean backgroundMode = SkyAgentAddon.config() != null && SkyAgentAddon.config().localBackgroundMode;
        if (!backgroundMode && !mc.isWindowActive() && controller.state() != RunState.IDLE
                && controller.state() != RunState.STOPPED && controller.state() != RunState.OFF) {
            emergencyStop(StopCode.FOCUS_LOST, Severity.WARNING, "Window lost focus");
            return;
        }

        if (controller.state() == RunState.STOPPED) {
            return;
        }

        if (KeybindManager.consumeClick(SkyAgentAddon.DEBUG_WALK_KEY)) {
            startDebugWalk(player);
        }
        if (debugWalk != null) {
            tickDebugWalk();
        }
        if (autoGapBridge != null) {
            BuildTickExecutor.Progress p = autoGapBridge.tick();
            if (p.status() == BuildTickExecutor.Status.DONE) {
                Kelpie.LOGGER.info("[SkyAgent gap-fallback] bridge DONE placed={}/{}; starting PathExecutor crossing to {}",
                        p.placedBlocks(), p.requiredBlocks(), autoGapFinalTarget.toShortString());
                autoGapBridge = null;
                autoGapStage = 3;
                debugWalk = PathExecutor.walkTo(this, Goal.block(autoGapFinalTarget)).sprint(false);
            } else if (p.status() == BuildTickExecutor.Status.STOPPED) {
                String why = p.reason();
                autoGapBridge = null;
                emergencyStop(StopCode.ROUTINE_FAILED, Severity.WARNING, "gap bridge failed: " + why);
            }
        }
        if (smokeGeneralBuild != null) {
            BuildTickExecutor.Progress p = smokeGeneralBuild.tick();
            String key = p.status() + ":" + p.placedBlocks() + ":" + p.phase() + ":" + p.reason();
            if (!key.equals(lastGeneralBuildLog)) {
                lastGeneralBuildLog = key;
                Kelpie.LOGGER.info("[SkyAgent general-build] status={} placed={}/{} phase={} reason={} coords={} held='{}'",
                        p.status(), p.placedBlocks(), p.requiredBlocks(), p.phase(), p.reason(),
                        mc.player == null ? "?" : mc.player.blockPosition().toShortString(), InputManager.heldSummary());
            }
            if (p.status() != BuildTickExecutor.Status.RUNNING) {
                BuildTickExecutor finished = smokeGeneralBuild;
                smokeGeneralBuild = null;
                if (p.status() == BuildTickExecutor.Status.DONE) {
                    if (smokeGeneralAccess != null) smokeGeneralAccess.releaseAll("general_build_done");
                    smokeGeneralAccess = null;
                    InputManager.releaseAll(this); RotationManager.cancelAll(this);
                    activity = "Ready";
                    controller.complete("General blueprint completed and verified");
                    Kelpie.LOGGER.info("[SkyAgent general-build] DONE placed={}/{} targets; released inputs held='{}'",
                            p.placedBlocks(), p.requiredBlocks(), InputManager.heldSummary());
                } else {
                    smokeGeneralAccess = null;
                    emergencyStop(StopCode.ROUTINE_FAILED, Severity.WARNING, "general build failed: " + p.reason());
                }
            }
        }
        if (localLogPhase > 0) tickLocalLogProbe();
    }

    /** Called by the screen-scoped panic handler. */
    public void panic(String detail) {
        if (isEnabled()) {
            emergencyStop(StopCode.PANIC_KEY, Severity.CRITICAL, detail);
        }
    }

    /** Called when the client leaves the world. IDLE stays armed; active work stops. */
    public void onConnectionLost() {
        if (!isEnabled()) {
            return;
        }
        RunState state = controller.state();
        if (state.active() || state == RunState.PAUSED_NEEDS_USER) {
            emergencyStop(StopCode.DISCONNECTED, Severity.WARNING, "Disconnected from world");
        }
    }

    /** Hard stop from every state; the first reason wins and the module stays enabled displaying STOPPED. */
    public void emergencyStop(StopCode code, Severity severity, String detail) {
        if (controller.state() == RunState.STOPPED) {
            return;
        }
        SafetyCoordinator safety = SkyAgentAddon.safety();
        if (safety != null) {
            var outcome = safety.stop(code.name(), detail, Instant.now());
            if ("tripped".equals(outcome.reason())) ChatUtil.sendPrefixed("§cStopped: " + detail);
            return;
        }
        // Defensive fallback if called before addon initialization: same release contract, no network/chat send.
        if (debugWalk != null) {
            debugWalk.cancel();
            debugWalk = null;
        }
        activity = "Stopped";
        PathExecutor.cancelAll(this);
        RotationManager.cancelAll(this);
        for (Module other : ModuleManager.getModules()) {
            if (other != this && other.isEnabled() && other.hasControl()) other.setEnabled(false);
        }
        InputManager.releaseEverything("SkyAgent stop: " + detail);
        StopReason reason = controller.stop(code, severity, detail);
        SessionJournal journal = SkyAgentAddon.journal();
        if (journal != null) journal.stop(Instant.now(), "Stopped: " + reason.detail(), code.name(), reason.detail());
        ChatUtil.sendPrefixed("§cStopped: " + reason.detail());
    }

    /** Called by the safety actuator: cancel this module's owned work without recursively re-entering emergencyStop. */
    void cancelOwnedForSafety(String reason) {
        if (debugWalk != null) {
            debugWalk.cancel();
            debugWalk = null;
        } 
        autoGapBridge = null;
        smokeGeneralBuild = null;
        smokeGeneralAccess = null;
        autoGapStage = 0;
        activity = "Stopping";
        PathExecutor.cancelAll(this);
        RotationManager.cancelAll(this);
        InputManager.releaseAll(this);
    }

    /** Called after the safety latch is tripped: put the controller in terminal STOPPED so no automation can act. */
    void enterSafetyStopped(String findingCode, String detail) {
        StopCode code = SafetyCoordinator.mapStopCode(findingCode);
        Severity severity = switch (code) {
            case PANIC_KEY -> Severity.CRITICAL;
            case SAFETY_GATE -> findingCode != null && (findingCode.contains("CLOSE_WATCHER") || findingCode.contains("CHECK_LIKE") || findingCode.contains("CONTROL_ANOMALY"))
                    ? Severity.CRITICAL : Severity.WARNING;
            default -> Severity.WARNING;
        };
        StopReason reason = controller.stop(code, severity, detail);
        activity = "Stopped: " + (reason == null ? detail : reason.code());
    }

    private void startDebugWalk(LocalPlayer player) {
        if (controller.state() != RunState.IDLE || debugWalk != null) {
            return;
        }
        int distance = (int) Math.round(debugWalkDistance.getDouble());
        double yaw = Math.toRadians(player.getYRot());
        int dx = (int) Math.round(-Math.sin(yaw) * distance);
        int dz = (int) Math.round(Math.cos(yaw) * distance);
        if (dx == 0 && dz == 0) {
            dz = distance;
        }
        BlockPos target = player.blockPosition().offset(dx, 0, dz);
        if (controller.beginScan() && controller.beginPlanning() && controller.beginRunning()) {
            activity = "Debug walk to " + target.toShortString();
            debugWalk = PathExecutor.walkTo(this, Goal.near(target, 1)).sprint(true);
            SessionJournal journal = SkyAgentAddon.journal();
            if (journal != null) {
                journal.goal(Instant.now(), "debug_walk:" + target.toShortString(), true, "user requested debug walk");
                journal.action(Instant.now(), "debug walk started", java.util.Map.of("target", target.toShortString()));
            }
        }
    }

    /** Development smoke only (AgentSmokeDriver): start the same debug walk a user key would start. */
    boolean startDebugWalkForSmoke() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        startDebugWalk(player);
        return debugWalk != null;
    }

    /** Dev-only local SkyBlock recon: walk through the normal agent path executor to an observed world position. */
    public boolean startWalkToForSmoke(BlockPos target) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || target == null || controller.state() != RunState.IDLE || debugWalk != null) return false;
        if (controller.beginScan() && controller.beginPlanning() && controller.beginRunning()) {
            activity = "Local recon walk to " + target.toShortString();
            debugWalk = PathExecutor.walkTo(this, Goal.block(target)).sprint(false);
            SessionJournal journal = SkyAgentAddon.journal();
            if (journal != null) {
                journal.goal(Instant.now(), "local_recon_walk:" + target.toShortString(), true, "dev-only local SkyBlock recon");
                journal.action(Instant.now(), "local recon walk started", java.util.Map.of("target", target.toShortString()));
            }
            return true;
        }
        return false;
    }

    /**
     * Automatic staging for a straight unreachable gap: normal PathExecutor walks to the edge, module-owned bridge
     * builder (smooth aim + real block/consumption verification) crosses the planned targets, then PathExecutor retries
     * the original target across the placed bridge. Bounded dev path; failure latches STOPPED.
     */
    boolean startAutoGapBridgeWalkForSmoke(BlockPos target, BlockPos firstBridgeTarget, int count, int stepX, int stepZ) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || target == null || firstBridgeTarget == null || count < 1
                || controller.state() != RunState.IDLE || debugWalk != null || autoGapBridge != null) return false;
        if (!(controller.beginScan() && controller.beginPlanning() && controller.beginRunning())) return false;
        autoGapFinalTarget = target;
        autoGapFirst = firstBridgeTarget;
        autoGapCount = count; autoGapStepX = stepX; autoGapStepZ = stepZ;
        autoGapStage = 1;
        BlockPos edge = new BlockPos(firstBridgeTarget.getX(), firstBridgeTarget.getY() + 1, firstBridgeTarget.getZ() - stepZ);
        activity = "Gap walk: approaching bridge edge " + edge.toShortString();
        debugWalk = PathExecutor.walkTo(this, Goal.block(edge)).sprint(false);
        SessionJournal journal = SkyAgentAddon.journal();
        if (journal != null) journal.goal(Instant.now(), "auto_gap_walk:" + target.toShortString(), true, "dev gap fallback: approach edge");
        return true;
    }

    /**
     * Dev gap detection: scan the dominant cardinal axis toward target for one contiguous missing-ground void
     * (solid -> gap -> solid, 1..24 columns) at the player's feet level, then use the staged automatic gap walk.
     */
    public boolean startAutoGapBridgeWalkForSmoke(BlockPos target) {
        LocalPlayer player = Minecraft.getInstance().player;
        Minecraft mc = Minecraft.getInstance();
        if (player == null || mc.level == null || target == null || controller.state() != RunState.IDLE || debugWalk != null || autoGapBridge != null) return false;
        BlockPos start = player.blockPosition();
        int dx = target.getX() - start.getX(), dz = target.getZ() - start.getZ();
        int stepX = 0, stepZ = 0;
        if (Math.abs(dz) >= Math.abs(dx) && dz != 0) stepZ = dz > 0 ? 1 : -1;
        else if (dx != 0) stepX = dx > 0 ? 1 : -1;
        else return false;
        int first = -1, gap = 0;
        for (int k = 1; k <= 48; k++) {
            BlockPos feet = start.offset(stepX * k, 0, stepZ * k);
            var below = mc.level.getBlockState(feet.below());
            var atFeet = mc.level.getBlockState(feet);
            // Short grass/ferns are non-solid passable plants, not a missing floor; only solid collision blocks matter.
            boolean ground = below.isSolid() && !atFeet.isSolid();
            if (!ground) {
                if (first < 0) first = k;
                gap++;
            } else if (first >= 0) break;
        }
        if (first < 0 || gap < 1 || gap > 24) return false;
        BlockPos firstTarget = start.offset(stepX * first, 0, stepZ * first).below();
        Kelpie.LOGGER.info("[SkyAgent gap-fallback] detected contiguous gap: firstTarget={} count={} step=({},{})", firstTarget.toShortString(), gap, stepX, stepZ);
        return startAutoGapBridgeWalkForSmoke(target, firstTarget, gap, stepX, stepZ);
    }

    /** Dev-only tree primitive probe on local Swofty: smooth aim at an observed oak log then hold real ATTACK. */
    public boolean startLocalLogProbeForSmoke(BlockPos logPos) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || logPos == null || controller.state() != RunState.IDLE) return false;
        if (!(controller.beginScan() && controller.beginPlanning() && controller.beginRunning())) return false;
        localLogTarget = logPos; localLogPhase = 1; localLogTicks = 0;
        activity = "Local log probe aim " + logPos.toShortString();
        Kelpie.LOGGER.info("[SkyAgent log-probe] start target={} block={}", logPos.toShortString(), Minecraft.getInstance().level.getBlockState(logPos).getBlock().getName().getString());
        return true;
    }

    /** Dev-only entry to drive any BuildTickExecutor plan/Access through the module's controller/input ownership. */
    public boolean startGeneralBlueprintForSmoke(BuildPlanner.Plan plan, BuildTickExecutor.Access access) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || plan == null || access == null || controller.state() != RunState.IDLE || smokeGeneralBuild != null) return false;
        if (!(controller.beginScan() && controller.beginPlanning() && controller.beginRunning())) return false;
        smokeGeneralBuild = new BuildTickExecutor(plan, access, 160);
        smokeGeneralAccess = access;
        lastGeneralBuildLog = "";
        activity = "General blueprint: " + plan.orderedTargets().size() + " targets";
        Kelpie.LOGGER.info("[SkyAgent general-build] START targets={} demand={}", plan.orderedTargets().size(), plan.requiredByBlock());
        return true;
    }
    private void tickLocalLogProbe() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || localLogTarget == null) { releaseLocalLogProbe(); emergencyStop(StopCode.ROUTINE_FAILED, Severity.WARNING, "log probe lost world"); return; }
        if (mc.level.getBlockState(localLogTarget).isAir()) {
            Kelpie.LOGGER.info("[SkyAgent log-probe] BROKEN target={} phase={} ticks={} held='{}'", localLogTarget.toShortString(), localLogPhase, localLogTicks, InputManager.heldSummary());
            localLogPhase = 0; InputManager.releaseAll(this); RotationManager.cancelAll(this);
            activity = "Ready"; controller.complete("Local oak log broken");
            SessionJournal journal = SkyAgentAddon.journal();
            if (journal != null) journal.action(Instant.now(), "local oak log broken", java.util.Map.of("target", localLogTarget.toShortString()));
            return;
        }
        localLogTicks++;
        if (localLogTicks > 160) { Kelpie.LOGGER.info("[SkyAgent log-probe] TIMEOUT target={} held='{}'", localLogTarget.toShortString(), InputManager.heldSummary()); releaseLocalLogProbe(); emergencyStop(StopCode.ROUTINE_FAILED, Severity.WARNING, "local log probe timeout"); return; }
        if (localLogPhase == 1) {
            if (localLogTicks == 1) RotationManager.lookAt(this, new net.minecraft.world.phys.Vec3(localLogTarget.getX()+0.5, localLogTarget.getY()+0.5, localLogTarget.getZ()+0.5), RotationManager.PRIORITY_AIM, 25f);
            if (RotationManager.isOnTarget(3f) && localLogTicks > 3) { localLogPhase = 2; InputManager.hold(this, io.github.bogdanvelicu.kelpie.util.input.InputKey.ATTACK, 160); Kelpie.LOGGER.info("[SkyAgent log-probe] camera on target; ATTACK held target={}", localLogTarget.toShortString()); }
            else if (localLogTicks % 10 == 0) Kelpie.LOGGER.info("[SkyAgent log-probe] aiming target={} ticks={} onTarget={} yaw={} pitch={}", localLogTarget.toShortString(), localLogTicks, RotationManager.isOnTarget(3f), mc.player.getYRot(), mc.player.getXRot());
        } else if (localLogTicks % 20 == 0) {
            Kelpie.LOGGER.info("[SkyAgent log-probe] mining target={} ticks={} block={} held='{}'", localLogTarget.toShortString(), localLogTicks, mc.level.getBlockState(localLogTarget).getBlock().getName().getString(), InputManager.heldSummary());
        }
    }
    private void releaseLocalLogProbe() { localLogPhase = 0; InputManager.release(this, io.github.bogdanvelicu.kelpie.util.input.InputKey.ATTACK); InputManager.releaseAll(this); RotationManager.cancelAll(this); }

    private void tickDebugWalk() {
        PathExecutor walk = debugWalk;
        if (walk == null || !walk.isDone()) {
            return;
        }
        debugWalk = null;
        if (walk.hasArrived()) {
            if (autoGapStage == 1) {
                autoGapStage = 2;
                activity = "Building " + autoGapCount + "-block bridge";
                java.util.List<BuildPlanner.Target> bridgeTargets = new ArrayList<>();
                for (int k = 0; k < autoGapCount; k++) {
                    bridgeTargets.add(new BuildPlanner.Target(autoGapFirst.getX() + autoGapStepX * k, autoGapFirst.getY(),
                            autoGapFirst.getZ() + autoGapStepZ * k, "minecraft:dirt", 0));
                }
                autoGapBridge = new BuildTickExecutor(BuildPlanner.plan(bridgeTargets, Math.max(1, autoGapCount)),
                        new MinecraftBridgeAccess(this, autoGapFirst.getX(), autoGapFirst.getY(), autoGapFirst.getZ(), autoGapStepX, autoGapStepZ), 120);
                Kelpie.LOGGER.info("[SkyAgent gap-fallback] edge reached; starting {}-block bridge at {}", autoGapCount, autoGapFirst.toShortString());
                return;
            }
            if (autoGapStage == 3) {
                autoGapStage = 0;
                activity = "Ready";
                controller.complete("Gap bridged and target reached");
                Kelpie.LOGGER.info("[SkyAgent gap-fallback] crossing complete; target reached {}", autoGapFinalTarget.toShortString());
                SessionJournal journal = SkyAgentAddon.journal();
                if (journal != null) journal.action(Instant.now(), "Gap bridged and target reached", java.util.Map.of("outcome", "ARRIVED"));
                return;
            }
            activity = "Ready";
            controller.complete("Debug walk arrived");
            SessionJournal journal = SkyAgentAddon.journal();
            if (journal != null) {
                journal.action(Instant.now(), "Debug walk arrived", java.util.Map.of("outcome", "ARRIVED"));
            }
        } else {
            String why = walk.failure();
            emergencyStop(StopCode.ROUTINE_FAILED, Severity.WARNING,
                    "Debug walk failed: " + (why == null || why.isBlank() ? "unknown" : why));
        }
    }

    @Override
    public HudComponent hudComponent() {
        return new HudComponent() {
            @Override
            public boolean visible() {
                return showHud.isEnabled();
            }

            @Override
            public void render(HudCanvas c) {
                RunState state = controller.state();
                StopReason stop = controller.lastStop();
                AgentConfig config = SkyAgentAddon.config();
                String held = InputManager.heldSummary();
                String activityText = state == RunState.STOPPED || state == RunState.PAUSED_NEEDS_USER
                        ? controller.statusNote() : activity;
                List<String[]> rows = new ArrayList<>();
                rows.add(new String[]{"State", state.name().replace('_', ' ')});
                rows.add(new String[]{"Activity", activityText});
                rows.add(new String[]{"Inputs", held.isEmpty() ? "none" : held});
                rows.add(new String[]{"Last stop", stop == null ? "--" : stop.code() + ": " + stop.detail()});
                rows.add(new String[]{"AI", SkyAgentAddon.secretStatus().summary(config)});
                rows.add(new String[]{"Budget", String.format(java.util.Locale.ROOT, "$%.2f/month cap", config.monthlyCloudBudgetUsd)});
                if (SkyAgentAddon.configWarning() != null) {
                    rows.add(new String[]{"Config", SkyAgentAddon.configWarning()});
                }
                int labelW = 0;
                int valueW = 0;
                for (String[] row : rows) {
                    labelW = Math.max(labelW, c.textWidth(row[0]));
                    valueW = Math.max(valueW, c.textWidth(row[1]));
                }
                int valueX = PANEL_X + PAD + labelW + 8;
                int panelW = valueX - PANEL_X + valueW + PAD;
                int rowH = c.lineHeight() + ROW_GAP;
                int panelH = PAD * 2 + rows.size() * rowH - ROW_GAP;
                c.rect(PANEL_X, PANEL_Y, panelW, panelH, PANEL_BG);
                int color = switch (state) {
                    case OFF, IDLE -> MUTED_COLOR;
                    case SCANNING, PLANNING, RUNNING -> VALUE_COLOR;
                    case PAUSED_NEEDS_USER -> PAUSE_COLOR;
                    case STOPPED -> DANGER_COLOR;
                };
                int y = PANEL_Y + PAD;
                for (String[] row : rows) {
                    c.text(row[0], PANEL_X + PAD, y, LABEL_COLOR);
                    c.text(row[1], valueX, y, color);
                    y += rowH;
                }
            }
        };
    }
}
