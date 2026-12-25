package io.github.bogdanvelicu.kelpie.agent.core;

/** Lifecycle of the SkyAgent layer. Kelpie's own module enabled state is tracked separately. */
public enum RunState {
    /** Agent module is disabled; no tick work and no HUD. */
    OFF,
    /** Enabled and ready for an explicit start. Never actuates by itself. */
    IDLE,
    /** Inspecting the account/world before choosing a plan. No movement. */
    SCANNING,
    /** Choosing a bounded plan. No movement. */
    PLANNING,
    /** Executing an owned routine/debug action. Only this state may actuate. */
    RUNNING,
    /** A check or ambiguity needs the user. Actuation is paused until explicitly cleared. */
    PAUSED_NEEDS_USER,
    /** A stop reason was recorded. Requires the user to disable/re-enable the module to reset. */
    STOPPED;

    /** States in which an owned routine may exist or be about to run. */
    public boolean active() {
        return this == SCANNING || this == PLANNING || this == RUNNING;
    }
}
