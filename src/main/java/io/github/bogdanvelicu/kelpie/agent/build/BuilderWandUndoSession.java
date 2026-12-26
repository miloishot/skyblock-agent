package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.List;

/**
 * Pure model of the documented single-use Builder's Wand undo offer. Only the most recent filled use is stored; a new
 * use replaces the old offer, and undo is allowed only before caller-provided expiry. Hypixel does not document the
 * exact undo timeout, so callers supply ttlMs; this class is the test-double policy, not server code.
 */
public final class BuilderWandUndoSession {
    public record Offer(List<BuilderWandModel.Target> targets, int inventoryRefund, int storageRefund, long expiresAtMs) { }
    public record Undo(boolean allowed, List<BuilderWandModel.Target> targets, int inventoryRefund, int storageRefund, String reason) { }
    private Offer latest;
    public synchronized void record(BuilderWandModel.Plan plan, long nowMs, long ttlMs) {
        if (plan == null || !plan.filled() || ttlMs <= 0 || nowMs < 0) return;
        latest = new Offer(BuilderWandModel.undoTargets(plan), plan.inventoryUsed(), plan.storageUsed(), nowMs + ttlMs);
    }
    public synchronized boolean hasOffer(long nowMs) { return latest != null && nowMs <= latest.expiresAtMs(); }
    public synchronized Undo undo(long nowMs) {
        if (latest == null) return new Undo(false, List.of(), 0, 0, "no_undo_offer");
        Offer o = latest; latest = null;
        if (nowMs < 0 || nowMs > o.expiresAtMs()) return new Undo(false, List.of(), 0, 0, "undo_expired");
        return new Undo(true, o.targets(), o.inventoryRefund(), o.storageRefund(), "latest_use_undone");
    }
    /** A second use invalidates the previous offer; only this new offer can be undone once. */
    public synchronized void clear() { latest = null; }
}
