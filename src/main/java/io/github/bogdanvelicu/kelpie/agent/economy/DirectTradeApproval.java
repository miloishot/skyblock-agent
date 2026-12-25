package io.github.bogdanvelicu.kelpie.agent.economy;

import java.util.LinkedHashMap;
import java.util.Map;

/** Explicit per-event user approval queue; trade/party/gift requests are never auto-accepted or auto-declined in chat. */
public final class DirectTradeApproval {
    public enum State { PENDING, APPROVED, DECLINED }
    public record Proposal(String id, String kind, String itemId, double quantity, String summary) {
        public Proposal {
            if (id == null || id.isBlank() || kind == null || kind.isBlank()) throw new IllegalArgumentException("id/kind required");
            if (!kind.matches("direct_trade|party_invite|coop_invite|gift")) throw new IllegalArgumentException("unsupported proposal kind");
            if (!(quantity > 0) || !Double.isFinite(quantity)) throw new IllegalArgumentException("quantity invalid");
            summary = summary == null ? "" : summary;
        }
    }
    private record Entry(Proposal proposal, State state) { }
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    public synchronized State submit(Proposal p) { entries.putIfAbsent(p.id(), new Entry(p, State.PENDING)); return entries.get(p.id()).state(); }
    public synchronized State state(String id) { Entry e = entries.get(id); return e == null ? null : e.state(); }
    /** Only an explicit user approval action may approve one pending proposal. */
    public synchronized boolean approveByUser(String id, boolean explicitUserApproval) {
        Entry e = entries.get(id); if (e == null || !explicitUserApproval || e.state() != State.PENDING) return false;
        entries.put(id, new Entry(e.proposal(), State.APPROVED)); return true;
    }
    public synchronized boolean declineByUser(String id, boolean explicitUserAction) {
        Entry e = entries.get(id); if (e == null || !explicitUserAction || e.state() != State.PENDING) return false;
        entries.put(id, new Entry(e.proposal(), State.DECLINED)); return true;
    }
    public synchronized int pendingCount() { return (int) entries.values().stream().filter(e -> e.state() == State.PENDING).count(); }
}
