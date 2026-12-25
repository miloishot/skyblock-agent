package io.github.bogdanvelicu.kelpie.agent.safety;

/** Priority-ordered local hard signals; any true stops. No Jev/network involved. */
public final class CheckDetector {
    public record Signals(boolean panic, boolean focusLost, boolean disconnected, boolean dead, boolean worldChanged,
                          boolean unexpectedTeleport, boolean forcedRotation, boolean heldSlotChangeUnexpected,
                          boolean unexpectedScreen, boolean lowHealth, boolean fallDanger, boolean inventoryAnomaly,
                          boolean purseAnomaly, boolean repeatedActionFailure, boolean marketMismatch,
                          boolean checkLikeChatOrPm) { }
    public record Finding(boolean stop, String code, String detail) {
        public static Finding safe() { return new Finding(false, "", ""); }
        public static Finding stop(String code, String detail) { return new Finding(true, code, detail); }
    }
    private CheckDetector() { }
    public static Finding detect(Signals s) {
        if (s == null) return Finding.stop("NO_SIGNAL_SNAPSHOT", "safety signals missing; fail closed");
        if (s.panic()) return Finding.stop("PANIC_KEY", "panic pressed");
        if (s.forcedRotation() || s.unexpectedTeleport())
            return Finding.stop("CONTROL_ANOMALY", "unexpected teleport or forced rotation");
        if (s.focusLost()) return Finding.stop("FOCUS_LOST", "window lost focus");
        if (s.disconnected()) return Finding.stop("DISCONNECTED", "disconnected from world");
        if (s.dead()) return Finding.stop("DEATH", "player died");
        if (s.worldChanged()) return Finding.stop("WORLD_CHANGED", "world changed");
        if (s.unexpectedScreen()) return Finding.stop("UNEXPECTED_SCREEN", "unexpected screen open");
        if (s.lowHealth() || s.fallDanger()) return Finding.stop("HEALTH_DANGER", "low health or fall danger");
        if (s.heldSlotChangeUnexpected()) return Finding.stop("HELD_SLOT_CHANGED", "unexpected held-slot change");
        if (s.inventoryAnomaly()) return Finding.stop("INVENTORY_ANOMALY", "inventory anomaly");
        if (s.purseAnomaly()) return Finding.stop("PURSE_ANOMALY", "purse anomaly");
        if (s.repeatedActionFailure()) return Finding.stop("REPEATED_ACTION_FAILURE", "repeated action failure");
        if (s.marketMismatch()) return Finding.stop("MARKET_MISMATCH", "market mismatch");
        if (s.checkLikeChatOrPm()) return Finding.stop("CHECK_LIKE_CHAT", "check-like chat/PM cue");
        return Finding.safe();
    }
}
