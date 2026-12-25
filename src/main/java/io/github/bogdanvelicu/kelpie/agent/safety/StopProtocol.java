package io.github.bogdanvelicu.kelpie.agent.safety;

import java.time.Instant;

/**
 * Fail-closed stop protocol: atomic latch first, then all cleanup/blocking/alert steps attempted exactly once even if
 * one actuator fails. No chat/rejoin/dispatch method exists. Only {@link #userReset()} clears the latch; automatic
 * resumption is impossible.
 */
public final class StopProtocol {
    public interface Actuator {
        void cancelOwnedRoutinesAndModules(String reason);
        void cancelPendingReplies(String reason);
        void cancelOwnedRotations(String reason);
        void releaseAllOwnedInputs(String reason);
        void keepGameOpen();
        void blockFurtherAutomation(String reason);
        void onAlert(AlertService.Alert alert);
        void journalIncident(AlertService.Alert alert);
    }
    public record StopOutcome(boolean stopped, CheckDetector.Finding finding, String reason) {
        public boolean automationAllowed() { return !stopped; }
    }
    private final FailsafeRegistry registry = new FailsafeRegistry();
    private final Actuator actuator;
    private final AlertService alerts;
    private CheckDetector.Finding latched;

    public StopProtocol(Actuator actuator, AlertService alerts) {
        if (actuator == null || alerts == null) throw new IllegalArgumentException("actuator/alerts required");
        this.actuator = actuator; this.alerts = alerts;
    }

    public synchronized StopOutcome evaluate(CheckDetector.Signals signals, PlayerObservationDetector.Observation obs,
                                             WorldChangeDetector.WorldFingerprint previous, WorldChangeDetector.WorldFingerprint current,
                                             Instant now) {
        if (latched != null) return new StopOutcome(true, latched, "already_tripped");
        CheckDetector.Finding f = registry.check(signals, obs, previous, current);
        if (!f.stop()) return new StopOutcome(false, f, "safe");
        return trip(f, now);
    }

    public synchronized StopOutcome trip(CheckDetector.Finding finding, Instant now) {
        if (latched != null) return new StopOutcome(true, latched, "already_tripped");
        if (finding == null || !finding.stop()) throw new IllegalArgumentException("only a stop finding can trip the latch");
        latched = finding; // atomic flag: no further automation may start from here
        String reason = finding.code() + ": " + finding.detail();
        safe(() -> actuator.cancelOwnedRoutinesAndModules(reason));
        safe(() -> actuator.cancelPendingReplies(reason));
        safe(() -> actuator.cancelOwnedRotations(reason));
        safe(() -> actuator.releaseAllOwnedInputs(reason));
        safe(actuator::keepGameOpen);
        safe(() -> actuator.blockFurtherAutomation(reason));
        AlertService.Alert alert = alerts.raise(finding.code(), finding.detail(), now);
        safe(() -> actuator.onAlert(alert));
        safe(() -> actuator.journalIncident(alert));
        return new StopOutcome(true, latched, "tripped");
    }

    public synchronized boolean tripped() { return latched != null; }
    public synchronized boolean automationAllowed() { return latched == null; }
    public synchronized CheckDetector.Finding latchedFinding() { return latched; }

    /** Explicit user action only; never called automatically by world change, timeout or task completion. */
    public synchronized void userReset() { latched = null; }

    private static void safe(Runnable action) {
        try { action.run(); } catch (RuntimeException ignored) { /* continue remaining cleanup: fail closed */ }
    }
}
