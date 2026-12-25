package io.github.bogdanvelicu.kelpie.agent.core;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/**
 * Pure SkyAgent run-state machine. It never touches Minecraft, inputs or networking, so every transition can be
 * tested off-game. Kelpie's {@code Module} lifecycle drives {@link #enable()} / {@link #disable()}; the module's
 * tick drives scan/plan/run/complete/pause/stop.
 *
 * <p>Only {@link RunState#RUNNING} permits an owned routine to actuate. {@link #stop} is terminal and idempotent:
 * the first reason wins, and a stopped agent must be reset by disabling and re-enabling its module.
 */
public final class AgentController {
    private final Clock clock;
    private RunState state = RunState.OFF;
    private long stateSinceMillis;
    private StopReason lastStop;
    private String statusNote = "Disabled";

    public AgentController() {
        this(Clock.systemUTC());
    }

    public AgentController(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.stateSinceMillis = clock.millis();
    }

    public synchronized RunState state() {
        return state;
    }

    public synchronized long stateSinceMillis() {
        return stateSinceMillis;
    }

    /** Last stop reason, or {@code null} if no stop has happened since the last reset. */
    public synchronized StopReason lastStop() {
        return lastStop;
    }

    /** Short human-readable note for the HUD (e.g. "Ready", "Debug walk to ..."). */
    public synchronized String statusNote() {
        return statusNote;
    }

    public synchronized boolean isActive() {
        return state.active();
    }

    public synchronized boolean canActuate() {
        return state == RunState.RUNNING;
    }

    /** Called when our module is enabled. This only arms the controller; it does not start a routine. */
    public synchronized boolean enable() {
        if (state != RunState.OFF && state != RunState.STOPPED) {
            return false;
        }
        move(RunState.IDLE, "Ready");
        lastStop = null;
        return true;
    }

    /** Called when our module is disabled. Terminal for this run; re-enabling arms a fresh IDLE controller. */
    public synchronized boolean disable() {
        boolean changed = state != RunState.OFF;
        state = RunState.OFF;
        stateSinceMillis = clock.millis();
        lastStop = null;
        statusNote = "Disabled";
        return changed;
    }

    /** IDLE -> SCANNING. */
    public synchronized boolean beginScan() {
        if (state != RunState.IDLE) {
            return false;
        }
        move(RunState.SCANNING, "Scanning account/world");
        return true;
    }

    /** SCANNING -> PLANNING. */
    public synchronized boolean beginPlanning() {
        if (state != RunState.SCANNING) {
            return false;
        }
        move(RunState.PLANNING, "Choosing a bounded plan");
        return true;
    }

    /** PLANNING -> RUNNING. Only from here may routines actuate. */
    public synchronized boolean beginRunning() {
        if (state != RunState.PLANNING) {
            return false;
        }
        move(RunState.RUNNING, "Running");
        return true;
    }

    /** RUNNING -> IDLE on normal completion. Not a stop; the last stop reason is left untouched. */
    public synchronized boolean complete(String note) {
        if (state != RunState.RUNNING) {
            return false;
        }
        move(RunState.IDLE, note == null || note.isBlank() ? "Completed" : note);
        return true;
    }

    /** SCANNING/PLANNING/RUNNING -> PAUSED_NEEDS_USER. Pause is explicit and blocks actuation. */
    public synchronized boolean pause(String note) {
        if (!state.active()) {
            return false;
        }
        move(RunState.PAUSED_NEEDS_USER, note == null || note.isBlank() ? "Needs user" : note);
        return true;
    }

    /** PAUSED_NEEDS_USER -> IDLE, only as an explicit user reset of a paused run. */
    public synchronized boolean resumeFromPause() {
        if (state != RunState.PAUSED_NEEDS_USER) {
            return false;
        }
        move(RunState.IDLE, "Paused run cleared; ready");
        return true;
    }

    /**
     * Terminal stop from any state. The first stop reason wins; repeated calls return it without changing state
     * or timestamp. Re-enabling the module is the explicit reset.
     */
    public synchronized StopReason stop(StopCode code, Severity severity, String detail) {
        if (state == RunState.STOPPED && lastStop != null) {
            return lastStop;
        }
        Instant now = Instant.ofEpochMilli(clock.millis());
        lastStop = new StopReason(code, severity, detail, now);
        state = RunState.STOPPED;
        stateSinceMillis = now.toEpochMilli();
        statusNote = lastStop.detail();
        return lastStop;
    }

    private void move(RunState next, String note) {
        state = next;
        stateSinceMillis = clock.millis();
        statusNote = note;
    }
}
