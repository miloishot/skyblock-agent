package io.github.bogdanvelicu.kelpie.agent;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.bogdanvelicu.kelpie.agent.config.AgentConfig;
import io.github.bogdanvelicu.kelpie.agent.config.AgentConfigStore;
import io.github.bogdanvelicu.kelpie.agent.config.SecretProvider;
import io.github.bogdanvelicu.kelpie.agent.memory.SessionJournal;
import io.github.bogdanvelicu.kelpie.agent.scheduler.ScheduleGateService;
import io.github.bogdanvelicu.kelpie.config.KeybindManager;
import io.github.bogdanvelicu.kelpie.module.ModuleManager;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;
import java.time.ZoneId;

/**
 * Startup wiring for the SkyAgent layer: extra feature keys, screen-scoped F10 panic handling and disconnect stop.
 * Called once from {@code Kelpie.onInitializeClient} after the module registry, keybind category and config exist.
 */
public final class SkyAgentAddon {
    /** Controls entry; default F10 so emergency stop works without binding anything first. */
    public static final String PANIC_KEY = "SkyAgent Panic";
    /** Controls entry; unbound by default so a dev walk can never start by accident. */
    public static final String DEBUG_WALK_KEY = "SkyAgent Debug Walk";
    /** Smoke-local manual routine key, registered only under skyagent.smoke. */
    public static final String LOCAL_ROUTINE_KEY = "SkyAgent Local Smoke Routine";
    public static final String LOCAL_TREE_ROUTINE_KEY = "SkyAgent Local Tree Routine";
    private static boolean initialized;
    private static AgentConfig config = AgentConfig.defaults();
    private static String configWarning;
    private static SecretProvider.SecretStatus secretStatus = new SecretProvider.SecretStatus(false, false);
    private static SessionJournal journal;
    private static SafetyCoordinator safety;
    private static ScheduleGateService scheduleGate;

    private SkyAgentAddon() {
    }

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        loadConfig();
        secretStatus = new SecretProvider().status();
        KeybindManager.register(PANIC_KEY, InputConstants.KEY_F10);
    KeybindManager.register(DEBUG_WALK_KEY);
    if (Boolean.getBoolean("skyagent.smoke")) {
        KeybindManager.register(LOCAL_ROUTINE_KEY, InputConstants.KEY_F9);
        KeybindManager.register(LOCAL_TREE_ROUTINE_KEY, InputConstants.KEY_F8);
    }

        // Leaving the world is a fail-closed stop for an active run (IDLE stays armed).
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            SkyAgentModule module = ModuleManager.get(SkyAgentModule.class);
            if (module != null) {
                module.onConnectionLost();
            }
        });

        // In a screen, keys do not reach the world key handler. Catch F10 on every screen so a stop still lands.
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) ->
                ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
                    if (!KeybindManager.matches(PANIC_KEY, event)) {
                        return true;
                    }
                    SkyAgentModule module = ModuleManager.get(SkyAgentModule.class);
                    if (module == null || !module.isEnabled()) {
                        return true;
                    }
                    module.panic("Panic key in screen");
                    return false;
                }));
    }

    /** Load non-secret settings from config/skyagent/config.json; never throws into client startup. */
    private static void loadConfig() {
        try {
            Path file = FabricLoader.getInstance().getConfigDir().resolve("skyagent").resolve("config.json");
            AgentConfigStore.LoadResult result = new AgentConfigStore(file).loadOrCreate();
            config = result.config();
            configWarning = result.warning();
        } catch (RuntimeException e) {
            config = AgentConfig.defaults();
            configWarning = "Config unavailable; using safe defaults: " + e.getMessage();
        }
        try {
        journal = SessionJournal.open(FabricLoader.getInstance().getConfigDir().resolve("skyagent").resolve("memory"),
                    ZoneId.of(config.timezone));
        } catch (java.io.IOException | RuntimeException e) {
            journal = null;
        }
        safety = new SafetyCoordinator();
        // Loads persisted counters/latch into a disabled controller; no timer or auto-start is wired here.
        Path schedulePath = FabricLoader.getInstance().getConfigDir().resolve("skyagent").resolve("schedule-gate.json");
        String smokeScheduleFile = System.getProperty("skyagent.smokeScheduleFile");
        if (Boolean.getBoolean("skyagent.smoke") && smokeScheduleFile != null && !smokeScheduleFile.isBlank()) {
            schedulePath = Path.of(smokeScheduleFile);
        }
        scheduleGate = new ScheduleGateService(schedulePath);
        AgentSmokeDriver.initIfRequested();
    }

    public static AgentConfig config() {
        return config;
    }

    /** Non-null when the config file was unreadable/invalid and safe defaults are in use. */
    public static String configWarning() {
        return configWarning;
    }

    /** Persistent session journal, or null if the memory directory could not be opened (never blocks startup). */
    public static SessionJournal journal() {
        return journal;
    }

    /** File-backed schedule gate/counters for explicit callers; restored disabled and never auto-started. */
    public static ScheduleGateService scheduleGate() {
        return scheduleGate;
    }

    /** Atomic safety latch/actuator shared by the module and future detectors. */
    static SafetyCoordinator safety() {
        return safety;
    }

    /** Presence booleans only; never exposes key values. */
    public static SecretProvider.SecretStatus secretStatus() {
        return secretStatus;
    }
}
