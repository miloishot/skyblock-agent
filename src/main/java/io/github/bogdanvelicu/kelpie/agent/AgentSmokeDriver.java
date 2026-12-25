package io.github.bogdanvelicu.kelpie.agent;

import io.github.bogdanvelicu.kelpie.Kelpie;
import io.github.bogdanvelicu.kelpie.agent.core.RunState;
import io.github.bogdanvelicu.kelpie.agent.core.Severity;
import io.github.bogdanvelicu.kelpie.agent.memory.ProfileSnapshot;
import io.github.bogdanvelicu.kelpie.agent.world.GameAccountReader;
import io.github.bogdanvelicu.kelpie.agent.movement.BridgeGeometry;
import io.github.bogdanvelicu.kelpie.agent.movement.BridgePlanner;
import io.github.bogdanvelicu.kelpie.agent.movement.BridgeTickExecutor;
import io.github.bogdanvelicu.kelpie.agent.movement.MinecraftBridgeAccess;
import io.github.bogdanvelicu.kelpie.agent.build.BuildDebugModel;
import io.github.bogdanvelicu.kelpie.agent.build.BuildDebugRenderer;
import io.github.bogdanvelicu.kelpie.agent.build.BuildPlanner;
import io.github.bogdanvelicu.kelpie.agent.build.BuildTickExecutor;
import io.github.bogdanvelicu.kelpie.agent.menu.MenuActionSelector;
import io.github.bogdanvelicu.kelpie.agent.routines.AgentRoutineModule;
import io.github.bogdanvelicu.kelpie.agent.routines.RoutineSession;
import io.github.bogdanvelicu.kelpie.agent.menu.MinecraftMenuAccess;
import io.github.bogdanvelicu.kelpie.config.KeybindManager;
import io.github.bogdanvelicu.kelpie.module.ModuleManager;
import io.github.bogdanvelicu.kelpie.util.input.InputManager;
import io.github.bogdanvelicu.kelpie.util.input.InputKey;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Development-only live smoke driver for Task 4. Runs only with {@code -Dskyagent.smoke=true} and after joining a
 * world (the local private recreation for our test). It enables the agent shell, captures HUD screenshots through
 * Minecraft's own screenshot API, starts one debug walk, then exercises the same emergency-stop path as F10 and
 * captures the STOPPED HUD. It never sends chat, never touches the network and cannot run in a normal launch.
 */
final class AgentSmokeDriver {
    private static final int SETTLE_TICKS = 25;
    private static final int SCREENSHOT_TICKS = 12;
    private static final int WALK_TIMEOUT_TICKS = 240;
    private static final boolean OBSERVE_ONLY = Boolean.getBoolean("skyagent.smokeObserve");
    private static final boolean ENTER_SKYBLOCK = Boolean.getBoolean("skyagent.smokeEnterSkyBlock");
    private static final boolean KEEP_OPEN = Boolean.getBoolean("skyagent.smokeKeepOpen");
    private static final boolean LOCAL_SKYBLOCK_TRIAL = Boolean.getBoolean("skyagent.smokeLocalSkyblockTrial");
    private static final boolean LOCAL_JERRY_PROBE = Boolean.getBoolean("skyagent.smokeLocalJerryProbe");
    private static final boolean LOCAL_BRIDGE_PROBE = Boolean.getBoolean("skyagent.smokeLocalBridgeOneBlock");
    private static BuildTickExecutor bridgeProbe;
    private static final boolean LOCAL_AUTO_GAP_WALK = Boolean.getBoolean("skyagent.smokeLocalAutoGapWalk");
    private static final boolean LOCAL_AUTO_GAP_DETECT = Boolean.getBoolean("skyagent.smokeLocalAutoGapDetect");
    private static final boolean LOCAL_ROUTINE_GAP_WALK = Boolean.getBoolean("skyagent.smokeLocalRoutineGapWalk");
    private static final boolean LOCAL_BREAK_LOG = Boolean.getBoolean("skyagent.smokeLocalBreakLog");
    private static final boolean LOCAL_ROUTINE_TREE = Boolean.getBoolean("skyagent.smokeLocalRoutineTree");
    private static final boolean LOCAL_WAIT_F9 = Boolean.getBoolean("skyagent.smokeLocalWaitF9");
    private static final boolean LOCAL_WAIT_F8 = Boolean.getBoolean("skyagent.smokeLocalWaitF8");
    private static final boolean LOCAL_SCHEDULED_GAP = Boolean.getBoolean("skyagent.smokeLocalScheduledGap");
    private static final boolean LOCAL_GENERAL_L_BUILD = Boolean.getBoolean("skyagent.smokeLocalGeneralLBuild");
    private static final boolean LOCAL_COLUMN_BUILD = Boolean.getBoolean("skyagent.smokeLocalColumnBuild");
    private static final boolean LOCAL_ROW_BUILD = Boolean.getBoolean("skyagent.smokeLocalRowBuild");
    private static List<BuildPlanner.Target> localLBuildTargets;
    private static io.github.bogdanvelicu.kelpie.agent.scheduler.GatedRoutineScheduler localScheduler;
    private static boolean edgeAligned;
    private static boolean bridgeGhostShot;
    private static int localLogsBroken;
    private static int localReadyTicks;
    private static boolean localNpcClicked;
    private static int stage;
    private static int ticks;
    private static boolean registered;
    private static boolean connectRequested;

    private AgentSmokeDriver() {
    }

    static void initIfRequested() {
        if (registered || !Boolean.getBoolean("skyagent.smoke")) {
            return;
        }
        registered = true;
        ClientTickEvents.END_CLIENT_TICK.register(AgentSmokeDriver::tick);
        Kelpie.LOGGER.info("[SkyAgent smoke] driver registered");
    }

    private static void tick(Minecraft mc) {
        SkyAgentModule module = ModuleManager.get(SkyAgentModule.class);
        if (module == null) {
            return;
        }
        switch (stage) {
            case 0 -> {
                if (mc.player != null && mc.level != null) {
                    stage = 1;
                    ticks = 0;
                    Kelpie.LOGGER.info("[SkyAgent smoke] joined world; windowActive={} singleplayer={}",
                            mc.isWindowActive(), mc.hasSingleplayerServer());
                } else if (!connectRequested && mc.gui.screen() != null
                        && mc.gui.screen().getClass().getSimpleName().equals("AccessibilityOnboardingScreen")) {
                    // Fresh private profile only: the dev smoke driver skips the first-run onboarding overlay.
                    mc.gui.setScreen(new TitleScreen());
                    Kelpie.LOGGER.info("[SkyAgent smoke] skipped accessibility onboarding in private test profile");
                } else if (!connectRequested && mc.gui.screen() instanceof TitleScreen) {
                    String address = System.getProperty("skyagent.smokeJoin", "127.0.0.1:25565");
                    ServerData data = new ServerData("SkyAgent Local", address, ServerData.Type.OTHER);
                    Kelpie.LOGGER.info("[SkyAgent smoke] title reached; requesting local connection to {}", address);
                    ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(address), data,
                            false, null);
                    connectRequested = true;
                    ticks = 0;
                } else if (connectRequested && ticks > 40 && mc.gui.screen() != null
                        && mc.gui.screen().getClass().getSimpleName().contains("Disconnected")) {
                    Kelpie.LOGGER.info("[SkyAgent smoke][recon] connection refused/disconnected; {} ticks={}", describeScreen(mc), ticks);
                    Screenshot.grab(mc, true);
                    stage = 99;
                    ticks = 0;
                } else if (connectRequested && ticks > 600) {
                    Kelpie.LOGGER.info("[SkyAgent smoke][recon] connection wait timed out; {} ticks={}", describeScreen(mc), ticks);
                    stage = 99;
                    ticks = 0;
                } else if (connectRequested && ticks > 0 && ticks % 200 == 0) {
                    Kelpie.LOGGER.info("[SkyAgent smoke] waiting for world; {} ticks={}", describeScreen(mc), ticks);
                } else if (!connectRequested && ticks > 0 && ticks % 100 == 0) {
                    Kelpie.LOGGER.info("[SkyAgent smoke] waiting for title screen; ticks={} screen={} windowActive={}",
                            ticks, mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName(),
                            mc.isWindowActive());
                }
            }
            case 1 -> {
                if (OBSERVE_ONLY) {
                    if (LOCAL_SKYBLOCK_TRIAL) {
                        if (ticks == SETTLE_TICKS) {
                            logRecon(mc, "lobby-settled");
                            Screenshot.grab(mc, true);
                        } else if (ticks > SETTLE_TICKS && ticks <= SETTLE_TICKS + 60) {
                            glideTowardLocalNpc(mc, (ticks - SETTLE_TICKS) / 60.0);
                            if (ticks == SETTLE_TICKS + 60) enterLocalSkyBlock(mc);
                        } else if (ticks > SETTLE_TICKS + 70 && mc.player != null && mc.player.blockPosition().getY() >= 90 && mc.gui.screen() == null
                                && (mc.isWindowActive() || (SkyAgentAddon.config() != null && SkyAgentAddon.config().localBackgroundMode))) {
                            logRecon(mc, "local-island-loaded");
                            Screenshot.grab(mc, true);
                        if (LOCAL_JERRY_PROBE) logTerrainColumns(mc);
                        if ((LOCAL_ROUTINE_TREE || LOCAL_WAIT_F8) && localReadyTicks < 60) {
                            localReadyTicks++;
                            if (localReadyTicks % 15 == 0) Kelpie.LOGGER.info("[SkyAgent smoke][local-trial] waiting island create/settle ticks={}/60 coords={}", localReadyTicks, mc.player.blockPosition().toShortString());
                            ticks++;
                            return;
                        }
                        module.setEnabled(true);
                        List<String> hotbarNames = new ArrayList<>();
                        for (int hb = 0; hb < 9; hb++) {
                            ItemStack hs = mc.player.getInventory().getItem(hb);
                            if (hs.isEmpty()) { hotbarNames.add(hb + ":<empty>"); continue; }
                            List<String> tips = hs.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player,
                                    net.minecraft.world.item.TooltipFlag.Default.NORMAL).stream().map(net.minecraft.network.chat.Component::getString).toList();
                            hotbarNames.add(hb + ":" + hs.getHoverName().getString() + " x" + hs.getCount() + " tips=" + tips);
                        }
                        Kelpie.LOGGER.info("[SkyAgent smoke][local-trial] hotbar={}", hotbarNames);
                            boolean started = LOCAL_ROW_BUILD ? startLocalRowBuild(mc, module)
                                    : LOCAL_COLUMN_BUILD ? startLocalColumnBuild(mc, module)
                                    : LOCAL_GENERAL_L_BUILD ? startLocalGeneralLBuild(mc, module)
                                    : LOCAL_SCHEDULED_GAP ? startScheduledGap()
                                    : (LOCAL_WAIT_F9 || LOCAL_WAIT_F8) ? true
                                    : LOCAL_ROUTINE_TREE ? startRoutineTreeHarvest()
                                    : LOCAL_BREAK_LOG ? module.startLocalLogProbeForSmoke(new BlockPos(4, 100, 10))
                                    : LOCAL_ROUTINE_GAP_WALK ? startRoutineGapWalk()
                                    : LOCAL_AUTO_GAP_DETECT ? module.startAutoGapBridgeWalkForSmoke(new BlockPos(9, 100, 32))
                                    : LOCAL_AUTO_GAP_WALK ? module.startAutoGapBridgeWalkForSmoke(new BlockPos(9, 100, 32), new BlockPos(7, 99, 16), 15, 0, 1)
                                    : LOCAL_BRIDGE_PROBE ? module.startWalkToForSmoke(new BlockPos(7, 100, 15))
                                    : LOCAL_JERRY_PROBE ? module.startWalkToForSmoke(new BlockPos(9, 100, 12)) : module.startDebugWalkForSmoke();
                            Kelpie.LOGGER.info("[SkyAgent smoke][local-trial] module enabled; local action start={} jerryProbe={} state={} coords={} yaw={}",
                                    started, LOCAL_JERRY_PROBE, module.controller().state(), mc.player.blockPosition().toShortString(), mc.player.getYRot());
                            stage = 4;
                            if (LOCAL_BREAK_LOG) stage = 40;
                            if (LOCAL_GENERAL_L_BUILD || LOCAL_COLUMN_BUILD || LOCAL_ROW_BUILD) stage = 45;
                            ticks = 0;
                        } else if (ticks > SETTLE_TICKS * 10) {
                            logRecon(mc, "local-island-timeout");
                            stage = 99;
                            ticks = 0;
                        }
                        ticks++;
                        return;
                    }
                    // Observe-only recon: module stays disabled, no movement/click/rotation/chat is performed.
                    if (ticks == SETTLE_TICKS) {
                        logRecon(mc, "settled");
                        Screenshot.grab(mc, true);
                    } else if (ENTER_SKYBLOCK && ticks > SETTLE_TICKS && ticks <= SETTLE_TICKS + 60) {
                        glideTowardLocalNpc(mc, (ticks - SETTLE_TICKS) / 60.0);
                        if (ticks == SETTLE_TICKS + 60) enterLocalSkyBlock(mc);
                    } else if (ticks == SETTLE_TICKS * 5) {
                        logRecon(mc, "second-sample");
                        Screenshot.grab(mc, true);
                        stage = 99;
                        ticks = 0;
                    } else if (ticks > SETTLE_TICKS * 8) {
                        logRecon(mc, "timeout-sample");
                        stage = 99;
                        ticks = 0;
                    }
                    ticks++;
                    return;
                }
                if (ticks >= SETTLE_TICKS && mc.isWindowActive()) {
                    module.setEnabled(true);
                    Kelpie.LOGGER.info("[SkyAgent smoke] module enabled; state={} panicBound={} debugWalkBound={}",
                            module.controller().state(), KeybindManager.isBound(SkyAgentAddon.PANIC_KEY),
                            KeybindManager.isBound(SkyAgentAddon.DEBUG_WALK_KEY));
                    ProfileSnapshot snap = GameAccountReader.passiveSnapshot(Instant.now());
                    Kelpie.LOGGER.info("[SkyAgent smoke][account] classification={} reason='{}' server={} area={} coords={} health={} mana={} hotbarKnown={} inventoryKnown={} equipmentKnown={} petKnown={} tabKnown={} sidebarKnown={}",
                            snap.classification, snap.classificationReason, snap.server.known() ? snap.server.value() : "UNKNOWN",
                            snap.area.known() ? snap.area.value() : "UNKNOWN",
                            snap.coords.known() ? snap.coords.value() : "UNKNOWN",
                            snap.health.known() ? snap.health.value() : "UNKNOWN",
                            snap.mana.known() ? snap.mana.value() : "UNKNOWN",
                            snap.hotbar.known(), snap.inventory.known(), snap.equipment.known(), snap.pet.known(),
                            snap.tab.known(), snap.sidebar.known());
                    stage = 2;
                    ticks = 0;
                } else if (ticks == SETTLE_TICKS * 4) {
                    Kelpie.LOGGER.info("[SkyAgent smoke] waiting for active window before enabling; windowActive={}",
                            mc.isWindowActive());
                }
            }
            case 2 -> {
                if (ticks >= SETTLE_TICKS) {
                    Screenshot.grab(mc, true);
                    Kelpie.LOGGER.info("[SkyAgent smoke] idle HUD screenshot requested; state={}",
                            module.controller().state());
                    stage = 3;
                    ticks = 0;
                }
            }
            case 3 -> {
                if (ticks >= SCREENSHOT_TICKS) {
                    boolean started = module.startDebugWalkForSmoke();
                    Kelpie.LOGGER.info("[SkyAgent smoke] debug walk start={} state={} note='{}' handLookConfig={}",
                            started, module.controller().state(), module.controller().statusNote(),
                            SkyAgentAddon.config().handLookEnabled);
                    stage = 4;
                    ticks = 0;
                }
            }
            case 4 -> {
                if (ticks <= 30 && mc.player != null) {
                    Kelpie.LOGGER.info("[SkyAgent smoke][camera] walkTick={} yaw={} pitch={} state={}",
                            ticks, mc.player.getYRot(), mc.player.getXRot(), module.controller().state());
                }
                if (ticks == 8) {
                    Screenshot.grab(mc, true);
                    Kelpie.LOGGER.info("[SkyAgent smoke] walking screenshot requested; state={} held='{}'",
                            module.controller().state(), InputManager.heldSummary());
                }
                AgentRoutineModule treeRoutineModule = (LOCAL_ROUTINE_TREE || LOCAL_WAIT_F8) ? ModuleManager.get(AgentRoutineModule.class) : null;
                boolean treeRoutineStillBusy = treeRoutineModule != null && treeRoutineModule.session().state() == RoutineSession.State.RUNNING;
                if (LOCAL_SCHEDULED_GAP && localScheduler != null && localScheduler.isArmed()) {
                    io.github.bogdanvelicu.kelpie.agent.scheduler.GatedScheduler.Decision sd = localScheduler.tick(System.currentTimeMillis(), true,
                            SkyAgentAddon.scheduleGate(), (id, goal, budget) -> {
                                AgentRoutineModule routines = ModuleManager.get(AgentRoutineModule.class);
                                if (routines == null) return false;
                                routines.setEnabled(true);
                                return routines.startRoutine(id, goal, budget, 5.0);
                            });
                    if (ticks < 3 || ticks % 100 == 0) Kelpie.LOGGER.info("[SkyAgent smoke][scheduled-gap] tick={} allowed={} reason={} armed={}", ticks, sd.allowed(), sd.reason(), localScheduler.isArmed());
                    if (!sd.allowed()) {
                        Kelpie.LOGGER.info("[SkyAgent smoke][scheduled-gap] DENIED after restart tick={} reason={} armed={} agentState={} runsToday={}",
                                ticks, sd.reason(), localScheduler.isArmed(), module.controller().state(), SkyAgentAddon.scheduleGate().runsToday());
                        Screenshot.grab(mc, true);
                        stage = 99; ticks = 0; return;
                    }
                    ticks++; return;
                }
                if (LOCAL_WAIT_F9) {
                    AgentRoutineModule routines = ModuleManager.get(AgentRoutineModule.class);
                    if (routines != null && routines.session().state() == RoutineSession.State.IDLE && module.controller().state() == RunState.IDLE) {
                        if (ticks % 100 == 0) Kelpie.LOGGER.info("[SkyAgent smoke][local-trial] waiting for manual F9 key ticks={} held='{}' coords={}", ticks, InputManager.heldSummary(), mc.player.blockPosition().toShortString());
                        ticks++; return;
                    }
                }
                if (LOCAL_WAIT_F8) {
                    AgentRoutineModule routines = ModuleManager.get(AgentRoutineModule.class);
                    if (routines != null && routines.session().state() == RoutineSession.State.IDLE && module.controller().state() == RunState.IDLE) {
                        if (ticks % 100 == 0) Kelpie.LOGGER.info("[SkyAgent smoke][local-trial] waiting for manual F8 key ticks={} held='{}' coords={}", ticks, InputManager.heldSummary(), mc.player.blockPosition().toShortString());
                        ticks++; return;
                    }
                }
                if ((module.controller().state() != RunState.RUNNING && !treeRoutineStillBusy) || (ticks >= WALK_TIMEOUT_TICKS && !LOCAL_AUTO_GAP_WALK && !LOCAL_AUTO_GAP_DETECT && !LOCAL_ROUTINE_GAP_WALK && !LOCAL_ROUTINE_TREE && !LOCAL_WAIT_F9 && !LOCAL_WAIT_F8 && !LOCAL_SCHEDULED_GAP)) {
                    Kelpie.LOGGER.info("[SkyAgent smoke] debug walk ended; state={} reason={} held='{}'",
                            module.controller().state(), module.controller().lastStop(), InputManager.heldSummary());
                    if (LOCAL_BRIDGE_PROBE && module.controller().state() == RunState.IDLE) {
                        stage = 30; ticks = 0; ticks++; return;
                    }
                    if ((LOCAL_AUTO_GAP_WALK || LOCAL_AUTO_GAP_DETECT || LOCAL_ROUTINE_GAP_WALK || LOCAL_ROUTINE_TREE || LOCAL_WAIT_F9 || LOCAL_WAIT_F8 || LOCAL_SCHEDULED_GAP) && module.controller().state() == RunState.IDLE) {
                        logRecon(mc, "auto-gap-walk-arrived");
                        Screenshot.grab(mc, true);
                        if (mc.player != null && mc.player.blockPosition().getZ() >= 31) {
                            interactWithLocalEntity(mc, new Vec3(9.5, 100, 33.5), "jerry-after-auto-gap");
                            stage = 32; ticks = 0; return;
                        }
                        stage = 99; ticks = 0; ticks++; return;
                    }
                    if (LOCAL_JERRY_PROBE && module.controller().state() == RunState.IDLE) {
                        stage = 20;
                        ticks = 0;
                        ticks++;
                        return;
                    }
                    if (module.controller().state() == RunState.RUNNING) {
                        module.emergencyStop(io.github.bogdanvelicu.kelpie.agent.core.StopCode.ROUTINE_FAILED,
                                Severity.WARNING, "smoke debug walk timed out");
                    }
                    stage = module.controller().state() == RunState.IDLE ? 5 : 10;
                    ticks = 0;
                }
            }
            case 5 -> {
                if (ticks >= SETTLE_TICKS) {
                    // emergencyStop above changed RUNNING->IDLE only if the walk completed; for a second panic run
                    // re-arm by toggling the module off/on so state is IDLE again.
                    if (module.controller().state() != RunState.IDLE) {
                        module.setEnabled(false);
                        ticks = 0;
                        stage = 6;
                    } else {
                        startPanicWalk(module);
                        stage = 7;
                        ticks = 0;
                    }
                }
            }
            case 6 -> {
                if (ticks >= 5) {
                    module.setEnabled(true);
                    Kelpie.LOGGER.info("[SkyAgent smoke] re-enabled for panic run; state={}", module.controller().state());
                    stage = 5;
                    ticks = 0;
                }
            }
            case 7 -> {
                if (module.controller().state() != RunState.RUNNING) {
                    stage = 8;
                    ticks = 0;
                    break;
                }
                if (ticks == 4) {
                    module.emergencyStop(io.github.bogdanvelicu.kelpie.agent.core.StopCode.PANIC_KEY,
                            Severity.CRITICAL, "smoke panic path (same as F10)");
                    Kelpie.LOGGER.info("[SkyAgent smoke] emergencyStop called; state={} reason={} held='{}'",
                            module.controller().state(), module.controller().lastStop(), InputManager.heldSummary());
                    stage = 9;
                    ticks = 0;
                }
            }
            case 8 -> {
                Kelpie.LOGGER.info("[SkyAgent smoke] debug walk could not reach RUNNING; state={} reason={}",
                        module.controller().state(), module.controller().lastStop());
                stage = 10;
                ticks = 0;
            }
            case 9 -> {
                if (ticks >= 8) {
                    Screenshot.grab(mc, true);
                    Kelpie.LOGGER.info("[SkyAgent smoke] STOPPED HUD screenshot requested; state={} held='{}'",
                            module.controller().state(), InputManager.heldSummary());
                    stage = 10;
                    ticks = 0;
                }
            }
            case 10 -> {
                if (ticks >= SCREENSHOT_TICKS) {
                    Kelpie.LOGGER.info("[SkyAgent smoke] complete; state={} lastStop={} held='{}'",
                            module.controller().state(), module.controller().lastStop(), InputManager.heldSummary());
                    stage = 11;
                    ticks = 0;
                    if (!KEEP_OPEN) mc.stop();
                }
            }
            case 99 -> {
                if (ticks >= SCREENSHOT_TICKS) {
                    Kelpie.LOGGER.info("[SkyAgent smoke][recon] complete; agentModuleState={} agentModuleEnabled={} localEnterHelperUsed={} (helper glide/interact is dev-only and not an agent routine)",
                            module.controller().state(), module.isEnabled(), ENTER_SKYBLOCK);
                    stage = 100;
                    ticks = 0;
                    if (!KEEP_OPEN) mc.stop();
                }
            }
            case 20 -> {
                if (ticks >= SETTLE_TICKS) {
                    logRecon(mc, "jerry-walk-arrived");
                    Screenshot.grab(mc, true);
                    interactWithLocalEntity(mc, new Vec3(9.5, 100, 12.5), "jerry");
                    stage = 21;
                    ticks = 0;
                }
            }
            case 21 -> {
                if (ticks == 20) {
                    Kelpie.LOGGER.info("[SkyAgent smoke][local-jerry] after-interact {}", describeScreen(mc));
                    Screenshot.grab(mc, true);
                    logOpenMenu(mc);
                }
                if (ticks >= 45) {
                    Screenshot.grab(mc, true);
                    if (mc.player != null) mc.player.closeContainer();
                    Kelpie.LOGGER.info("[SkyAgent smoke][local-jerry] menu closed by recon helper; agent walk state={}", module.controller().state());
                    stage = 99;
                    ticks = 0;
                }
            }
            case 30 -> {
                if (ticks < SETTLE_TICKS) break;
                if (!edgeAligned) {
                    // Dev probe: sneak-overhang at the edge exposes the side face for a real placement.
                    InputManager.hold(module, InputKey.SNEAK);
                    if (mc.player.getZ() < 16.15 && ticks < SETTLE_TICKS + 45) {
                        InputManager.hold(module, InputKey.FORWARD, 1);
                        if (ticks % 5 == 0) Kelpie.LOGGER.info("[SkyAgent smoke][local-bridge] aligning edge z={} held='{}'", mc.player.getZ(), InputManager.heldSummary());
                        break;
                    }
                    InputManager.release(module, InputKey.FORWARD);
                    edgeAligned = true;
                    Kelpie.LOGGER.info("[SkyAgent smoke][local-bridge] edge aligned z={} coords={} held='{}'", mc.player.getZ(), mc.player.blockPosition().toShortString(), InputManager.heldSummary());
                }
                if (bridgeProbe == null) {
                    logRecon(mc, "bridge-edge-arrived");
                    bridgeProbe = new BuildTickExecutor(BuildPlanner.plan(bridgeGhostTargets(), 20),
                            new MinecraftBridgeAccess(module, 7, 99, 16, 0, 1), 120);
                    Kelpie.LOGGER.info("[SkyAgent smoke][local-bridge] probe started; coords={} yaw={} pitch={} hotbar0='{}'", mc.player.blockPosition().toShortString(), mc.player.getYRot(), mc.player.getXRot(), mc.player.getInventory().getItem(0).getHoverName().getString());
                }
                BuildTickExecutor.Progress p = bridgeProbe.tick();
                BuildDebugRenderer.publish(BuildDebugModel.snapshot(
                        BuildPlanner.plan(bridgeGhostTargets(), 20),
                        p.placedBlocks(), 0, true, p.phase(), p.reason()));
                if (!bridgeGhostShot && p.status() == BuildTickExecutor.Status.RUNNING) {
                    bridgeGhostShot = true;
                    Screenshot.grab(mc, true);
                    Kelpie.LOGGER.info("[SkyAgent smoke][local-bridge] ghost overlay screenshot requested phase={} reason={}", p.phase(), p.reason());
                }
                if (ticks % 5 == 0 || p.status() != BuildTickExecutor.Status.RUNNING) Kelpie.LOGGER.info("[SkyAgent smoke][local-bridge] status={} placed={}/{} phase={} reason={} coords={} held='{}'", p.status(), p.placedBlocks(), p.requiredBlocks(), p.phase(), p.reason(), mc.player.blockPosition().toShortString(), InputManager.heldSummary());
                if (p.status() != BuildTickExecutor.Status.RUNNING) {
                    logRecon(mc, "bridge-probe-ended");
                    Screenshot.grab(mc, true);
                    InputManager.releaseAll(module);
                    bridgeProbe = null;
                    if (p.status() == BuildTickExecutor.Status.DONE && p.placedBlocks() >= 15) {
                        boolean crossStarted = module.startWalkToForSmoke(new BlockPos(9, 100, 32));
                        Kelpie.LOGGER.info("[SkyAgent smoke][local-bridge] crossing completed bridge via PathExecutor start={} state={} coords={}",
                                crossStarted, module.controller().state(), mc.player.blockPosition().toShortString());
                        stage = 31;
                        ticks = 0;
                        return;
                    }
                    stage = 99; ticks = 0;
                }
            }
            case 31 -> {
                if (ticks <= 30 && ticks % 5 == 0 && mc.player != null) {
                    Kelpie.LOGGER.info("[SkyAgent smoke][local-bridge] crossing tick={} coords={} yaw={} pitch={} state={} held='{}'",
                            ticks, mc.player.blockPosition().toShortString(), mc.player.getYRot(), mc.player.getXRot(),
                            module.controller().state(), InputManager.heldSummary());
                }
                if (module.controller().state() != RunState.RUNNING || ticks >= WALK_TIMEOUT_TICKS) {
                    Kelpie.LOGGER.info("[SkyAgent smoke][local-bridge] bridge crossing ended state={} reason={} held='{}' coords={}",
                            module.controller().state(), module.controller().lastStop(), InputManager.heldSummary(),
                            mc.player == null ? "?" : mc.player.blockPosition().toShortString());
                    logRecon(mc, "bridge-cross-ended");
                    Screenshot.grab(mc, true);
                    InputManager.releaseAll(module);
                    if (module.controller().state() == RunState.IDLE && mc.player != null && mc.player.blockPosition().getZ() >= 31) {
                        interactWithLocalEntity(mc, new Vec3(9.5, 100, 33.5), "jerry-after-bridge");
                        stage = 32;
                        ticks = 0;
                    } else {
                        stage = 99;
                        ticks = 0;
                    }
                }
            }
            case 32 -> {
                if (ticks == 20) {
                    Kelpie.LOGGER.info("[SkyAgent smoke][local-jerry-after-bridge] after-interact {}", describeScreen(mc));
                    Screenshot.grab(mc, true);
                    logOpenMenu(mc);
                }
                if (ticks == 25 && mc.player != null) {
                    MenuActionSelector.Decision selected = MinecraftMenuAccess.clickVerifiedSlot(mc, "Jerry The Assistant", 11, "Patch Notes");
                    Kelpie.LOGGER.info("[SkyAgent smoke][local-jerry-after-bridge] selector allowed={} slot={} reason={}", selected.allowed(), selected.slot(), selected.reason());
                }
                if (ticks == 30) {
                    Kelpie.LOGGER.info("[SkyAgent smoke][local-jerry-after-bridge] after-click {}", describeScreen(mc));
                    Screenshot.grab(mc, true);
                    logOpenMenu(mc);
                }
                if (ticks >= 45) {
                    if (mc.player != null) mc.player.closeContainer();
                    Kelpie.LOGGER.info("[SkyAgent smoke][local-jerry-after-bridge] menu closed state={} held='{}'",
                            module.controller().state(), InputManager.heldSummary());
                    stage = 99;
                    ticks = 0;
                }
            }
            case 40 -> {
                if (ticks % 20 == 0 && mc.player != null) {
                    Kelpie.LOGGER.info("[SkyAgent smoke][local-log] tick={} state={} targetBlock={} coords={} held='{}'",
                            ticks, module.controller().state(), mc.level.getBlockState(new BlockPos(4,100,10)).getBlock().getName().getString(),
                            mc.player.blockPosition().toShortString(), InputManager.heldSummary());
                }
                if (module.controller().state() == RunState.IDLE && mc.player != null) {
                    int nextY = 101 + localLogsBroken;
                    BlockPos next = new BlockPos(4, nextY, 10);
                    String nextName = mc.level.getBlockState(next).getBlock().getName().getString().toLowerCase(java.util.Locale.ROOT);
                    if (localLogsBroken < 5 && nextName.contains("log")) {
                        localLogsBroken++;
                        boolean again = module.startLocalLogProbeForSmoke(next);
                        Kelpie.LOGGER.info("[SkyAgent smoke][local-log] trunk log {} target={} name={} restart={}", localLogsBroken, next.toShortString(), nextName, again);
                        ticks = 0;
                        return;
                    }
                }
                if (module.controller().state() != RunState.RUNNING || ticks > 220) {
                    Kelpie.LOGGER.info("[SkyAgent smoke][local-log] ended state={} reason={} targetAir={} held='{}'",
                            module.controller().state(), module.controller().lastStop(), mc.level.getBlockState(new BlockPos(4,100,10)).isAir(), InputManager.heldSummary());
                    Screenshot.grab(mc, true);
                    if (LOCAL_BREAK_LOG && module.controller().state() == RunState.IDLE) {
                        boolean walk = module.startWalkToForSmoke(new BlockPos(4, 100, 10));
                        Kelpie.LOGGER.info("[SkyAgent smoke][local-log] walk to trunk base for pickup start={} state={}", walk, module.controller().state());
                        stage = 41; ticks = 0;
                    } else { stage = 99; ticks = 0; }
                }
            }
            case 41 -> {
                if (ticks % 10 == 0 && mc.player != null) Kelpie.LOGGER.info("[SkyAgent smoke][local-log] pickup walk tick={} state={} coords={} oakLogs={} held='{}'",
                        ticks, module.controller().state(), mc.player.blockPosition().toShortString(), oakLogCount(mc), InputManager.heldSummary());
                if (module.controller().state() != RunState.RUNNING || ticks > 160) { stage = 42; ticks = 0; InputManager.releaseAll(module); }
            }
            case 42 -> {
                if (ticks == 60 && mc.player != null) {
                    Kelpie.LOGGER.info("[SkyAgent smoke][local-log] pickup settled coords={} oakLogs={} held='{}'", mc.player.blockPosition().toShortString(), oakLogCount(mc), InputManager.heldSummary());
                    Screenshot.grab(mc, true);
                    stage = 99; ticks = 0;
                }
            }
            case 45 -> {
                if (ticks % 20 == 0 && mc.player != null) {
                    Kelpie.LOGGER.info("[SkyAgent smoke][local-general-l] tick={} state={} coords={} yaw={} pitch={} dirt={} held='{}'",
                            ticks, module.controller().state(), mc.player.blockPosition().toShortString(), mc.player.getYRot(), mc.player.getXRot(),
                            itemCount(mc, "minecraft:dirt"), InputManager.heldSummary());
                }
                if (module.controller().state() != RunState.RUNNING || ticks > 500) {
                    int verified = 0;
                    StringBuilder blocks = new StringBuilder();
                    if (localLBuildTargets != null) for (BuildPlanner.Target t : localLBuildTargets) {
                        String actual = BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(new BlockPos(t.x(), t.y(), t.z())).getBlock()).toString();
                        boolean ok = actual.equals(t.blockId()); if (ok) verified++;
                        if (blocks.length() > 0) blocks.append(",");
                        blocks.append("(").append(t.x()).append(",").append(t.y()).append(",").append(t.z()).append(")=").append(actual).append(ok ? ":OK" : ":BAD");
                    }
                    Kelpie.LOGGER.info("[SkyAgent smoke][local-general-l] ENDED state={} reason={} expected={} verified={}/{} blocks={} dirt={} held='{}' coords={}",
                            module.controller().state(), module.controller().lastStop(), localLBuildTargets == null ? 0 : localLBuildTargets.size(), verified,
                            localLBuildTargets == null ? 0 : localLBuildTargets.size(), blocks, itemCount(mc, "minecraft:dirt"), InputManager.heldSummary(),
                            mc.player == null ? "?" : mc.player.blockPosition().toShortString());
                    Screenshot.grab(mc, true);
                    stage = 99; ticks = 0;
                }
            }
            default -> {
            }
        }
        ticks++;
    }

    private static void logRecon(Minecraft mc, String phase) {
        ProfileSnapshot snap = GameAccountReader.passiveSnapshot(Instant.now());
        Kelpie.LOGGER.info("[SkyAgent smoke][recon] phase={} screen={} coords={} rot=({},{}) classification={} reason='{}' server={} area={} health={} mana={} hotbarKnown={} inventoryKnown={} equipmentKnown={} petKnown={} tabKnown={} sidebarKnown={} state={} moduleEnabled={}",
                phase, describeScreen(mc),
                mc.player == null ? "UNKNOWN" : mc.player.blockPosition().toShortString(),
                mc.player == null ? "?" : String.format("%.1f", mc.player.getYRot()),
                mc.player == null ? "?" : String.format("%.1f", mc.player.getXRot()),
                snap.classification, snap.classificationReason, snap.server.known() ? snap.server.value() : "UNKNOWN",
                snap.area.known() ? snap.area.value() : "UNKNOWN", snap.coords.known() ? snap.coords.value() : "UNKNOWN",
                snap.health.known() ? snap.health.value() : "UNKNOWN", snap.mana.known() ? snap.mana.value() : "UNKNOWN",
                snap.hotbar.known(), snap.inventory.known(), snap.equipment.known(), snap.pet.known(), snap.tab.known(), snap.sidebar.known(),
                ModuleManager.get(SkyAgentModule.class).controller().state(), ModuleManager.get(SkyAgentModule.class).isEnabled());
    }

    private static int oakLogCount(Minecraft mc) {
        if (mc.player == null) return -1;
        int count = 0;
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            var stack = mc.player.getInventory().getItem(i);
            if (!stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals("minecraft:oak_log")) count += stack.getCount();
        }
        return count;
    }

    private static int itemCount(Minecraft mc, String id) {
        if (mc.player == null) return -1;
        int count = 0;
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            var stack = mc.player.getInventory().getItem(i);
            if (!stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(id)) count += stack.getCount();
        }
        return count;
    }

    private static boolean startLocalGeneralLBuild(Minecraft mc, SkyAgentModule module) {
        List<int[]> bases = new ArrayList<>();
        for (int z = 13; z >= 10; z--) for (int x = 12; x >= 9; x--) {
            int[][] cells = {{x, z}, {x, z + 1}, {x + 1, z}};
            boolean ok = true;
            for (int[] c : cells) {
                BlockPos feet = new BlockPos(c[0], 100, c[1]);
                if (!mc.level.getBlockState(feet).isAir() || !mc.level.getBlockState(feet.below()).isSolid()
                        || !mc.level.getBlockState(feet.above()).isAir()) { ok = false; break; }
            }
            if (!ok) continue;
            bases.add(new int[]{x, z});
        }
        int choice = Math.floorMod(Integer.getInteger("skyagent.smokeLBuildChoice", 0), Math.max(1, bases.size()));
        List<BuildPlanner.Target> targets = new ArrayList<>();
        if (!bases.isEmpty()) {
            int bx = bases.get(choice)[0], bz = bases.get(choice)[1];
            int[][] cells = {{bx, bz}, {bx, bz + 1}, {bx + 1, bz}};
            for (int[] c : cells) targets.add(new BuildPlanner.Target(c[0], 100, c[1], "minecraft:dirt", 0));
        }
        localLBuildTargets = targets;
        BuildPlanner.Plan plan = BuildPlanner.plan(targets, 20);
        Kelpie.LOGGER.info("[SkyAgent smoke][local-general-l] discovered bases={} choice={} targets={} planAccepted={} reason={}",
                bases.stream().map(b -> "(" + b[0] + "," + b[1] + ")").toList(), choice,
                targets.stream().map(t -> "(" + t.x() + "," + t.y() + "," + t.z() + ")").toList(), plan.accepted(), plan.reason());
        if (!plan.accepted()) return false;
        boolean started = module.startGeneralBlueprintForSmoke(plan, new io.github.bogdanvelicu.kelpie.agent.build.MinecraftBuildAccess(module));
        Kelpie.LOGGER.info("[SkyAgent smoke][local-general-l] start={} state={}", started, module.controller().state());
        return started;
    }

    private static boolean startLocalColumnBuild(Minecraft mc, SkyAgentModule module) {
        List<BuildPlanner.Target> targets = new ArrayList<>();
        outer:
        for (int z = 13; z >= 10; z--) for (int x = 12; x >= 9; x--) {
            boolean ok = true;
            for (int y = 100; y <= 104; y++) if (!mc.level.getBlockState(new BlockPos(x, y, z)).isAir()) { ok = false; break; }
            if (!ok || !mc.level.getBlockState(new BlockPos(x, 99, z)).isSolid()) continue;
            for (int y = 100; y <= 104; y++) targets.add(new BuildPlanner.Target(x, y, z, "minecraft:dirt", 0));
            break outer;
        }
        localLBuildTargets = targets;
        BuildPlanner.Plan plan = BuildPlanner.plan(targets, 20);
        Kelpie.LOGGER.info("[SkyAgent smoke][local-column] targets={} planAccepted={} reason={}",
                targets.stream().map(t -> "(" + t.x() + "," + t.y() + "," + t.z() + ")").toList(), plan.accepted(), plan.reason());
        if (!plan.accepted()) return false;
        boolean started = module.startGeneralBlueprintForSmoke(plan, new io.github.bogdanvelicu.kelpie.agent.build.MinecraftBuildAccess(module));
        Kelpie.LOGGER.info("[SkyAgent smoke][local-column] start={} state={}", started, module.controller().state());
        return started;
    }

    private static boolean startLocalRowBuild(Minecraft mc, SkyAgentModule module) {
        List<BuildPlanner.Target> targets = new ArrayList<>();
        outer:
        for (int z = 11; z >= 10; z--) for (int x = 12; x >= 8; x--) {
            boolean ok = true;
            for (int k = 0; k < 5; k++) {
                BlockPos feet = new BlockPos(x, 100, z + k);
                if (!mc.level.getBlockState(feet).isAir() || !mc.level.getBlockState(feet.below()).isSolid()
                        || !mc.level.getBlockState(feet.above()).isAir()) { ok = false; break; }
            }
            if (!ok) continue;
            for (int k = 0; k < 5; k++) targets.add(new BuildPlanner.Target(x, 100, z + k, "minecraft:dirt", 0));
            break outer;
        }
        localLBuildTargets = targets;
        BuildPlanner.Plan plan = BuildPlanner.plan(targets, 20);
        Kelpie.LOGGER.info("[SkyAgent smoke][local-row] targets={} planAccepted={} reason={}",
                targets.stream().map(t -> "(" + t.x() + "," + t.y() + "," + t.z() + ")").toList(), plan.accepted(), plan.reason());
        if (!plan.accepted()) return false;
        boolean started = module.startGeneralBlueprintForSmoke(plan, new io.github.bogdanvelicu.kelpie.agent.build.MinecraftBuildAccess(module));
        Kelpie.LOGGER.info("[SkyAgent smoke][local-row] start={} state={}", started, module.controller().state());
        return started;
    }

    /** Dev-only local-stack helper: click the Swofty Prototype Lobby SkyBlock NPC to enter the local island. */
    private static void enterLocalSkyBlock(Minecraft mc) {
        if (localNpcClicked || mc.player == null || mc.level == null) return;
        localNpcClicked = true;
        Vec3 target = new Vec3(-9.5, 75, -6.5);
        Entity best = null;
        double bestDistance = Double.MAX_VALUE;
        int logged = 0;
        for (Entity e : mc.level.entitiesForRendering()) {
            double d = e.position().distanceToSqr(target);
            if (d < 9.0) {
                Kelpie.LOGGER.info("[SkyAgent smoke][recon] nearby-entity class={} id={} name='{}' pos={} distance={}",
                        e.getClass().getSimpleName(), e.getId(), e.getName().getString(), e.position(), Math.sqrt(d));
                logged++;
                if (d < bestDistance) { best = e; bestDistance = d; }
            }
        }
        if (best == null) {
            Kelpie.LOGGER.info("[SkyAgent smoke][recon] local-skyblock-npc not found nearby; nearbyLogged={}", logged);
            return;
        }
        mc.player.connection.send(new ServerboundInteractPacket(best.getId(), InteractionHand.MAIN_HAND, new Vec3(0, 1, 0), false));
        Kelpie.LOGGER.info("[SkyAgent smoke][recon] local-skyblock-npc interact sent entityId={} class={} name='{}' pos={}",
                best.getId(), best.getClass().getSimpleName(), best.getName().getString(), best.position());
    }

    private static void interactWithLocalEntity(Minecraft mc, Vec3 target, String label) {
        if (mc.player == null || mc.level == null) return;
        Entity best = null; double bestDistance = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering()) {
            double d = e.position().distanceToSqr(target);
            if (d < 16.0) {
                Kelpie.LOGGER.info("[SkyAgent smoke][local-jerry] nearby-entity class={} id={} name='{}' pos={} distance={}",
                        e.getClass().getSimpleName(), e.getId(), e.getName().getString(), e.position(), Math.sqrt(d));
                if (d < bestDistance) { best = e; bestDistance = d; }
            }
        }
        if (best == null) { Kelpie.LOGGER.info("[SkyAgent smoke][local-jerry] target not found label={}", label); return; }
        mc.player.connection.send(new ServerboundInteractPacket(best.getId(), InteractionHand.MAIN_HAND, new Vec3(0, 1, 0), false));
        Kelpie.LOGGER.info("[SkyAgent smoke][local-jerry] interact sent label={} entityId={} class={} name='{}' pos={}",
                label, best.getId(), best.getClass().getSimpleName(), best.getName().getString(), best.position());
    }

    private static void logOpenMenu(Minecraft mc) {
        if (mc.player == null) return;
        try {
            var menu = mc.player.containerMenu;
            StringBuilder items = new StringBuilder();
            int nonEmpty = 0;
            for (int i = 0; i < menu.slots.size(); i++) {
                ItemStack stack = menu.slots.get(i).getItem();
                if (!stack.isEmpty()) {
                    nonEmpty++;
                    if (items.length() < 900) items.append("slot=").append(i).append(" count=").append(stack.getCount())
                            .append(" item='").append(stack.getHoverName().getString()).append("'; ");
                }
            }
            Kelpie.LOGGER.info("[SkyAgent smoke][local-jerry] menu class={} slots={} nonEmpty={} items={}",
                    menu.getClass().getSimpleName(), menu.slots.size(), nonEmpty, items);
        } catch (RuntimeException e) {
            Kelpie.LOGGER.info("[SkyAgent smoke][local-jerry] menu-read failed: {}", e.getClass().getSimpleName());
        }
    }

    private static void logTerrainColumns(Minecraft mc) {
        if (mc.level == null) return;
        for (int z = 8; z <= 36; z++) {
            StringBuilder row = new StringBuilder("z=").append(z).append(" top-non-air:");
            for (int x = 0; x <= 16; x++) {
                for (int y = 110; y >= 90; y--) {
                    var block = mc.level.getBlockState(new BlockPos(x, y, z));
                    if (!block.isAir()) {
                        row.append(" x").append(x).append("=").append(y).append(":").append(block.getBlock().getName().getString());
                        break;
                    }
                }
            }
            Kelpie.LOGGER.info("[SkyAgent smoke][local-terrain] {}", row);
        }
        StringBuilder gap = new StringBuilder("gap-scan y60..110 x-64..64 z15..31 hits:");
        int hits = 0;
        for (int z = 15; z <= 31; z++) for (int x = -64; x <= 64; x++) for (int y = 110; y >= 60; y--) {
            var block = mc.level.getBlockState(new BlockPos(x, y, z));
            if (!block.isAir()) {
                hits++;
                if (gap.length() < 3000) gap.append(" (").append(x).append(',').append(y).append(',').append(z).append("):").append(block.getBlock().getName().getString());
                break;
            }
        }
        Kelpie.LOGGER.info("[SkyAgent smoke][local-terrain] {} count={}", gap, hits);
    }

    private static List<BuildPlanner.Target> bridgeGhostTargets() {
        List<BuildPlanner.Target> targets = new ArrayList<>();
        for (int z = 16; z <= 30; z++) targets.add(new BuildPlanner.Target(7, 99, z, "minecraft:dirt", 0));
        return targets;
    }

    /**
     * Dev-only local-stack helper: old branch prototype lobby has no direct SkyBlock command; move the dev client
     * across its empty plaza to the NPC interaction point. The server is local, offline-mode, anticheat disabled.
     */
    private static void glideTowardLocalNpc(Minecraft mc, double progress) {
        if (mc.player == null) return;
        double x = 11.5 + (-8.2 - 11.5) * progress;
        double z = 0.5 + (-5.6 - 0.5) * progress;
        double dx = -9.5 - x, dz = -6.5 - z;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        mc.player.setPos(x, 75.0, z);
        mc.player.setYRot(yaw);
        mc.player.setXRot(5.0f);
    }

    /** Dev-only diagnostics: include screen title and Component fields so a disconnect reason is visible in the log. */
    private static String describeScreen(Minecraft mc) {
        if (mc.gui.screen() == null) return "screen=none";
        var s = mc.gui.screen();
        StringBuilder b = new StringBuilder("screen=").append(s.getClass().getSimpleName());
        try {
            var m = s.getClass().getMethod("getTitle");
            Object title = m.invoke(s);
            if (title != null) b.append(" title=").append(String.valueOf(title).replaceAll("\\s+", " "));
        } catch (Exception ignored) { }
        for (Class<?> c = s.getClass(); c != null && c.getName().startsWith("net.minecraft"); c = c.getSuperclass()) {
            for (var f : c.getDeclaredFields()) {
                try {
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                    String tn = f.getType().getName();
                    if (tn.endsWith("DisconnectionDetails")) {
                        f.setAccessible(true);
                        Object d = f.get(s);
                        if (d != null) {
                            Object reason = d.getClass().getMethod("reason").invoke(d);
                            b.append(" details.reason=").append(String.valueOf(reason).replaceAll("\\s+", " "));
                        }
                        continue;
                    }
                    if (!tn.endsWith("Component") && !tn.endsWith("FormattedText") && f.getType() != String.class) continue;
                    f.setAccessible(true);
                    Object v = f.get(s);
                    if (v != null) b.append(' ').append(f.getName()).append('=').append(String.valueOf(v).replaceAll("\\s+", " "));
                } catch (Exception ignored) { }
            }
        }
        String out = b.toString();
        return out.length() > 500 ? out.substring(0, 500) : out;
    }

    private static void startPanicWalk(SkyAgentModule module) {
        boolean started = module.startDebugWalkForSmoke();
        Kelpie.LOGGER.info("[SkyAgent smoke] second debug walk start={} state={}",
                started, module.controller().state());
    }

    private static boolean startRoutineGapWalk() {
        AgentRoutineModule routines = ModuleManager.get(AgentRoutineModule.class);
        if (routines == null) return false;
        routines.setEnabled(true);
        boolean ok = routines.startRoutine("local_gap_bridge_walk", "gap_walk_local_9_100_32", 400, 5.0);
        Kelpie.LOGGER.info("[SkyAgent smoke][routine] enabled={} started={} activity={}", routines.isEnabled(), ok, routines.activity());
        return ok;
    }

    private static boolean startRoutineTreeHarvest() {
        AgentRoutineModule routines = ModuleManager.get(AgentRoutineModule.class);
        if (routines == null) return false;
        routines.setEnabled(true);
        boolean ok = routines.startRoutine(io.github.bogdanvelicu.kelpie.agent.routines.LocalTreeHarvestRoutine.ID,
                io.github.bogdanvelicu.kelpie.agent.routines.LocalTreeHarvestRoutine.GOAL, 600, 5.0);
        Kelpie.LOGGER.info("[SkyAgent smoke][routine-tree] enabled={} started={} activity={}", routines.isEnabled(), ok, routines.activity());
        return ok;
    }

    private static boolean startScheduledGap() {
        io.github.bogdanvelicu.kelpie.agent.scheduler.ScheduleGateService gate = SkyAgentAddon.scheduleGate();
        if (gate == null) return false;
        gate.enable(); // explicit smoke-test user approval for this local run only
        localScheduler = new io.github.bogdanvelicu.kelpie.agent.scheduler.GatedRoutineScheduler();
        boolean lowCap = Boolean.getBoolean("skyagent.smokeLocalScheduledLowCap");
        boolean paid = Boolean.getBoolean("skyagent.smokeLocalScheduledPaid");
        io.github.bogdanvelicu.kelpie.agent.scheduler.GatedScheduler.Window window = new io.github.bogdanvelicu.kelpie.agent.scheduler.GatedScheduler.Window(
                java.time.ZoneOffset.UTC, java.time.LocalTime.MIDNIGHT, java.time.LocalTime.of(23, 59, 59, 999_000_000), false);
        boolean armed = localScheduler.arm(new io.github.bogdanvelicu.kelpie.agent.scheduler.GatedRoutineScheduler.Plan(
                io.github.bogdanvelicu.kelpie.agent.routines.LocalGapBridgeWalkRoutine.ID,
                io.github.bogdanvelicu.kelpie.agent.routines.LocalGapBridgeWalkRoutine.GOAL, window, 400, 1,
                lowCap ? 0.10 : 5.0, 10.0, (lowCap || paid) ? 0.25 : 0.0));
        Kelpie.LOGGER.info("[SkyAgent smoke][scheduled-gap] explicit smoke enable + arm={} gateEnabled={}", armed, gate.isEnabled());
        return armed;
    }
}
