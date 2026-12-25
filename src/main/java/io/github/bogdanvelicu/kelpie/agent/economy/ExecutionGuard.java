package io.github.bogdanvelicu.kelpie.agent.economy;

/** Verifies every confirm-screen field against the approved intent; any mismatch aborts with no confirmation. */
public final class ExecutionGuard {
    public record Intent(String sessionId, String title, String itemId, String fingerprint, double quantity, double unitPrice, double total) { }
    public record Screen(String sessionId, String title, String itemId, String fingerprint, double quantity, double unitPrice, double total) { }
    public record Decision(boolean ok, String reason) { }
    public static Decision verify(Intent expected, Screen observed) {
        if (expected == null || observed == null) return new Decision(false, "missing_intent_or_screen");
        if (!expected.sessionId().equals(observed.sessionId())) return new Decision(false, "session_mismatch");
        if (!expected.title().equals(observed.title())) return new Decision(false, "title_mismatch");
        if (!expected.itemId().equals(observed.itemId()) || !expected.fingerprint().equals(observed.fingerprint())) return new Decision(false, "item_or_fingerprint_mismatch");
        if (Math.abs(expected.quantity() - observed.quantity()) > 1e-6) return new Decision(false, "quantity_mismatch");
        if (Math.abs(expected.unitPrice() - observed.unitPrice()) > 1e-6) return new Decision(false, "unit_price_mismatch");
        double expectedTotal = expected.quantity() * expected.unitPrice();
        if (Math.abs(expected.total() - expectedTotal) > 1e-4 || Math.abs(expected.total() - observed.total()) > 1e-4) return new Decision(false, "total_mismatch");
        if (!(expected.quantity() > 0) || expected.unitPrice() < 0) return new Decision(false, "invalid_intent_numbers");
        return new Decision(true, "confirm_fields_match_intent");
    }
}
