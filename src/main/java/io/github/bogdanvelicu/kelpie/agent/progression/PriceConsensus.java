package io.github.bogdanvelicu.kelpie.agent.progression;

import java.util.List;

/** Safely combines independent price quotes; disagreement/staleness never becomes a usable price. */
public final class PriceConsensus {
    private PriceConsensus() { }
    public record Result(boolean agreed, double coins, String reason) { }
    public static Result agreement(List<ProgressState.PriceQuote> quotes, long nowMs, long maxAgeMs) {
        if (quotes == null || quotes.isEmpty()) return new Result(false, 0, "missing_price");
        double min = Double.POSITIVE_INFINITY, max = 0;
        for (ProgressState.PriceQuote q : quotes) {
            if (q == null) return new Result(false, 0, "missing_price");
            if (q.observedAtMs() > nowMs || nowMs - q.observedAtMs() > maxAgeMs) return new Result(false, 0, "stale_price");
            min = Math.min(min, q.coins()); max = Math.max(max, q.coins());
        }
        if (max - min > 1e-6) return new Result(false, 0, "price_source_disagreement");
        return new Result(true, min, "agreed");
    }
}
