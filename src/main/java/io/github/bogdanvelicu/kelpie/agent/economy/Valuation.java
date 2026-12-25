package io.github.bogdanvelicu.kelpie.agent.economy;

import java.util.List;

/** Conservative after-tax valuation for a liquid item; any missing/stale/conflicting/low-volume evidence => not tradable. */
public record Valuation(String itemId, boolean tradable, double bid, double ask, double buyUnitPrice, double sellUnitPrice,
                        double expectedUnitMargin, double afterTaxMarginFraction, long volume, long observedAtMs,
                        List<String> sources, String reason) {
    public Valuation { sources = List.copyOf(sources); }
    public record Policy(long maxAgeMs, double maxDisagreementFraction, long minVolume, double minAfterTaxMarginFraction) {
        public Policy {
            if (maxAgeMs <= 0 || !Double.isFinite(maxDisagreementFraction) || maxDisagreementFraction <= 0 || minVolume < 0
                    || !Double.isFinite(minAfterTaxMarginFraction)) throw new IllegalArgumentException("valuation policy invalid");
        }
    }
    public static Valuation evaluate(String itemId, PriceBook book, long nowMs, Policy policy, FeeModel fees) {
        PriceBook.Consensus c = book.consensus(itemId, nowMs, policy.maxAgeMs(), policy.maxDisagreementFraction(), policy.minVolume());
        if (!c.usable()) return new Valuation(itemId,false,c.bid(),c.ask(),0,0,0,0,c.volume(),c.observedAtMs(),c.sources(),c.reason());
        double buy = c.ask(); // conservative: buy at worst observed ask
        double sellNet = c.bid() * (1 - fees.bazaarSalesTaxFraction()); // conservative: sell at worst bid minus tax
        double margin = sellNet - buy;
        double marginFraction = buy <= 0 ? 0 : margin / buy;
        if (margin <= 0) return new Valuation(itemId,false,c.bid(),c.ask(),buy,sellNet,margin,marginFraction,c.volume(),c.observedAtMs(),c.sources(),"non_positive_after_tax_margin");
        if (marginFraction + 1e-12 < policy.minAfterTaxMarginFraction()) return new Valuation(itemId,false,c.bid(),c.ask(),buy,sellNet,margin,marginFraction,c.volume(),c.observedAtMs(),c.sources(),"below_min_margin");
        return new Valuation(itemId,true,c.bid(),c.ask(),buy,sellNet,margin,marginFraction,c.volume(),c.observedAtMs(),c.sources(),"tradable_agreed_two_sources");
    }
}
