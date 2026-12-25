package io.github.bogdanvelicu.kelpie.agent.core;

/** Machine-readable causes for leaving an active run. */
public enum StopCode {
    PANIC_KEY,
    FOCUS_LOST,
    DISCONNECTED,
    MODULE_DISABLED,
    ROUTINE_FAILED,
    USER_STOPPED,
    WORLD_CHANGED,
    SAFETY_GATE
}
