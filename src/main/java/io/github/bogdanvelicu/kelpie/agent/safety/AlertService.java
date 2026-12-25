package io.github.bogdanvelicu.kelpie.agent.safety;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Local alert/evidence ledger for HUD/journal; optional sound/screenshot flags are requests only, never auto-chat. */
public final class AlertService {
    public record Alert(String code, String detail, Instant at, boolean soundRequested, boolean screenshotRequested) { }
    private final List<Alert> alerts = new ArrayList<>();
    private final boolean soundEnabled, screenshotEnabled;
    public AlertService(boolean soundEnabled, boolean screenshotEnabled) { this.soundEnabled = soundEnabled; this.screenshotEnabled = screenshotEnabled; }
    public synchronized Alert raise(String code, String detail, Instant at) {
        Alert a = new Alert(code == null ? "SAFETY_STOP" : code, detail == null ? "" : detail, at == null ? Instant.now() : at,
                soundEnabled, screenshotEnabled);
        alerts.add(a);
        return a;
    }
    public synchronized List<Alert> alerts() { return List.copyOf(alerts); }
}
