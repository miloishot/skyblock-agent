package io.github.bogdanvelicu.kelpie.agent;

import io.github.bogdanvelicu.kelpie.Kelpie;
import io.github.bogdanvelicu.kelpie.agent.core.RunState;
import io.github.bogdanvelicu.kelpie.agent.core.Severity;
import io.github.bogdanvelicu.kelpie.agent.memory.ProfileSnapshot;
import io.github.bogdanvelicu.kelpie.agent.world.GameAccountReader;
import io.github.bogdanvelicu.kelpie.config.KeybindManager;
import io.github.bogdanvelicu.kelpie.module.ModuleManager;
import io.github.bogdanvelicu.kelpie.util.input.InputManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import java.time.Instant;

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
                } else if (connectRequested && ticks > 0 && ticks % 200 == 0) {
                    Kelpie.LOGGER.info("[SkyAgent smoke] waiting for world; screen={} ticks={}",
                            mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName(), ticks);
                } else if (!connectRequested && ticks > 0 && ticks % 100 == 0) {
                    Kelpie.LOGGER.info("[SkyAgent smoke] waiting for title screen; ticks={} screen={} windowActive={}",
                            ticks, mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName(),
                            mc.isWindowActive());
                }
            }
            case 1 -> {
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
                if (module.controller().state() != RunState.RUNNING || ticks >= WALK_TIMEOUT_TICKS) {
                    Kelpie.LOGGER.info("[SkyAgent smoke] debug walk ended; state={} reason={} held='{}'",
                            module.controller().state(), module.controller().lastStop(), InputManager.heldSummary());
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
                    mc.stop();
                }
            }
            default -> {
            }
        }
        ticks++;
    }

    private static void startPanicWalk(SkyAgentModule module) {
        boolean started = module.startDebugWalkForSmoke();
        Kelpie.LOGGER.info("[SkyAgent smoke] second debug walk start={} state={}",
                started, module.controller().state());
    }
}
