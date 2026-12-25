package io.github.bogdanvelicu.kelpie.agent.economy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure timestamped multi-source quote book. A purchase valuation is usable only when at least two independent sources
 * agree within tolerance, both are fresh, and observed volume passes the caller's floor. No network fetch lives here.
 */
public final class PriceBook {
    public record Quote(String itemId, String source, double bid, double ask, double lowestBin, double npcValue,
                        long volume, long observedAtMs) {
        public Quote {
            if (itemId == null || itemId.isBlank() || source == null || source.isBlank()) throw new IllegalArgumentException("itemId/source required");
            if (!Double.isFinite(bid) || bid < 0 || !Double.isFinite(ask) || ask <= 0 || !Double.isFinite(lowestBin) || lowestBin < 0
                    || !Double.isFinite(npcValue) || npcValue < 0 || volume < 0 || observedAtMs <= 0) throw new IllegalArgumentException("quote values invalid");
        }
    }
    public record Consensus(boolean usable, double bid, double ask, double lowestBin, double npcValue, long volume,
                            List<String> sources, long observedAtMs, String reason) {
        public Consensus { sources = List.copyOf(sources); }
    }
    private final Map<String, List<Quote>> quotes = new LinkedHashMap<>();
    public synchronized void record(Quote q) {
        List<Quote> list = quotes.computeIfAbsent(q.itemId(), k -> new ArrayList<>());
        list.removeIf(old -> old.source().equals(q.source()));
        list.add(q);
        list.sort(Comparator.comparing(Quote::source));
    }
    public synchronized List<Quote> quotes(String itemId) { return List.copyOf(quotes.getOrDefault(itemId, List.of())); }
    /**
     * Two-source consensus. bid/ask use the conservative side (lower bid, higher ask) so valuation never flatters margin.
     */
    public synchronized Consensus consensus(String itemId, long nowMs, long maxAgeMs, double maxDisagreementFraction, long minVolume) {
        List<Quote> qs = quotes.getOrDefault(itemId, List.of());
        if (qs.isEmpty()) return new Consensus(false,0,0,0,0,0,List.of(),0,"missing_quote");
        if (qs.size() < 2) return new Consensus(false,0,0,0,0,0,qs.stream().map(Quote::source).toList(),qs.get(0).observedAtMs(),"needs_two_independent_sources");
        double ref = qs.get(0).ask();
        long observed = 0;
        double bid = Double.POSITIVE_INFINITY, ask = 0, lowestBin = Double.POSITIVE_INFINITY, npc = Double.POSITIVE_INFINITY;
        long volume = Long.MAX_VALUE;
        for (Quote q : qs) {
            if (q.observedAtMs() > nowMs || nowMs - q.observedAtMs() > maxAgeMs) return new Consensus(false,0,0,0,0,0,List.of(q.source()),q.observedAtMs(),"stale_quote");
            if (Math.abs(q.ask() - ref) / Math.max(1e-9, ref) > maxDisagreementFraction) return new Consensus(false,0,0,0,0,0,qs.stream().map(Quote::source).toList(),observed,"price_source_disagreement");
            bid = Math.min(bid, q.bid()); ask = Math.max(ask, q.ask()); lowestBin = Math.min(lowestBin, q.lowestBin());
            npc = Math.min(npc, q.npcValue()); volume = Math.min(volume, q.volume()); observed = Math.max(observed, q.observedAtMs());
        }
        if (volume < minVolume) return new Consensus(false,0,0,0,0,0,qs.stream().map(Quote::source).toList(),observed,"low_volume");
        return new Consensus(true,bid,ask,lowestBin,npc,volume,qs.stream().map(Quote::source).toList(),observed,"agreed");
    }
}
