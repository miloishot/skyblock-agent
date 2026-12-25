package io.github.bogdanvelicu.kelpie.agent;

import io.github.bogdanvelicu.kelpie.Kelpie;
import io.github.bogdanvelicu.kelpie.agent.core.Severity;
import io.github.bogdanvelicu.kelpie.agent.core.StopCode;
import io.github.bogdanvelicu.kelpie.agent.memory.SessionJournal;
import io.github.bogdanvelicu.kelpie.agent.routines.AgentRoutineModule;
import io.github.bogdanvelicu.kelpie.agent.safety.AlertService;
import io.github.bogdanvelicu.kelpie.agent.safety.CheckDetector;
import io.github.bogdanvelicu.kelpie.agent.safety.StopProtocol;
import io.github.bogdanvelicu.kelpie.module.Module;
import io.github.bogdanvelicu.kelpie.module.ModuleManager;
import io.github.bogdanvelicu.kelpie.util.input.InputManager;
import io.github.bogdanvelicu.kelpie.util.path.PathExecutor;
import io.github.bogdanvelicu.kelpie.util.rotation.RotationManager;

import java.time.Instant;

/**
 * Real game-side StopProtocol.Actuator: atomic latch → cancel owned routines/other controlling modules cleanly →
 * release all keys/buttons → cancel rotations → keep game open → block automation/controller STOPPED → alert/journal.
 * No chat/rejoin/reconnect action exists.
 */
final class SafetyCoordinator {
    private final AlertService alerts = new AlertService(false, false);
    private final StopProtocol protocol;

    SafetyCoordinator() {
        this.protocol = new StopProtocol(new GameActuator(), alerts);
    }

    StopProtocol protocol() { return protocol; }
    AlertService alerts() { return alerts; }
    boolean tripped() { return protocol.tripped(); }
    void userReset() { protocol.userReset(); }

    StopProtocol.StopOutcome stop(String code, String detail, Instant now) {
        StopProtocol.StopOutcome o = protocol.trip(CheckDetector.Finding.stop(code, detail), now);
        if ("tripped".equals(o.reason())) Kelpie.LOGGER.warn("[SkyAgent safety] tripped {} detail={}", code, detail);
        return o;
    }

    private final class GameActuator implements StopProtocol.Actuator {
        @Override public void cancelOwnedRoutinesAndModules(String reason) {
            SkyAgentModule module = ModuleManager.get(SkyAgentModule.class);
            if (module != null) module.cancelOwnedForSafety(reason);
            AgentRoutineModule routines = ModuleManager.get(AgentRoutineModule.class);
            if (routines != null) {
                routines.session().stop("safety:" + reason);
                InputManager.releaseAll(routines);
                if (routines.isEnabled()) routines.setEnabled(false);
            }
            for (Module other : ModuleManager.getModules()) {
                if (other != module && other != routines && other.isEnabled() && other.hasControl()) {
                    other.setEnabled(false);
                }
            }
            Kelpie.LOGGER.warn("[SkyAgent safety] owned routines/modules canceled: {}", reason);
        }
        @Override public void cancelPendingReplies(String reason) {
            // ChatOrchestrator is not wired into a live sender yet; when it is, its epoch/cancelPending is called here.
            Kelpie.LOGGER.info("[SkyAgent safety] pending replies canceled hook (no live chat sender wired)");
        }
        @Override public void cancelOwnedRotations(String reason) {
            SkyAgentModule module = ModuleManager.get(SkyAgentModule.class);
            if (module != null) RotationManager.cancelAll(module);
            RotationManager.reset();
        }
        @Override public void releaseAllOwnedInputs(String reason) {
            InputManager.releaseEverything(reason);
            Kelpie.LOGGER.warn("[SkyAgent safety] released all owned inputs: {}", reason);
        }
        @Override public void keepGameOpen() {
            // Deliberately no disconnect/close/rejoin call.
        }
        @Override public void blockFurtherAutomation(String reason) {
            SkyAgentModule module = ModuleManager.get(SkyAgentModule.class);
            if (module != null) module.enterSafetyStopped(protocol.latchedFinding().code(), protocol.latchedFinding().detail());
        }
        @Override public void onAlert(AlertService.Alert alert) {
            Kelpie.LOGGER.warn("[SkyAgent safety] alert code={} sound={} screenshot={}", alert.code(), alert.soundRequested(), alert.screenshotRequested());
        }
        @Override public void journalIncident(AlertService.Alert alert) {
            SessionJournal journal = SkyAgentAddon.journal();
            if (journal == null) return;
            if (!journal.active()) journal.start(alert.at(), "safety incident");
            journal.stop(alert.at(), "safety stop: " + alert.detail(), alert.code(), alert.detail());
        }
    }

    static StopCode mapStopCode(String findingCode) {
        if (findingCode == null) return StopCode.SAFETY_GATE;
        return switch (findingCode) {
            case "PANIC_KEY" -> StopCode.PANIC_KEY;
            case "FOCUS_LOST" -> StopCode.FOCUS_LOST;
            case "DISCONNECTED" -> StopCode.DISCONNECTED;
            case "WORLD_CHANGED", "WORLD_UNKNOWN" -> StopCode.WORLD_CHANGED;
            default -> StopCode.SAFETY_GATE;
        };
    }
}
