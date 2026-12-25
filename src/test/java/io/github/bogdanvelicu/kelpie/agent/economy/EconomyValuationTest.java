package io.github.bogdanvelicu.kelpie.agent.economy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EconomyValuationTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final Valuation.Policy POLICY = new Valuation.Policy(30 * 60_000L, 0.02, 100, 0.01);
    private static final FeeModel FEES = FeeModel.configuredDefaults();

    private static PriceBook.Quote q(String id, String source, double bid, double ask, long volume, long observed) {
        return new PriceBook.Quote(id, source, bid, ask, ask, 5, volume, observed);
    }

    @Test
    void twoFreshAgreeingSourcesProduceAfterTaxTradableValuation() {
        PriceBook b = new PriceBook();
        b.record(q("ENCHANTED_WHEAT","bazaar",110,100,500,NOW-1000));
        b.record(q("ENCHANTED_WHEAT","independent",109.5,100.5,400,NOW-2000));
        Valuation v = Valuation.evaluate("ENCHANTED_WHEAT", b, NOW, POLICY, FEES);
        assertTrue(v.tradable(), v.reason());
        assertEquals(100.5, v.buyUnitPrice());
        assertEquals(109.5 * (1 - FEES.bazaarSalesTaxFraction()), v.sellUnitPrice(), 1e-9);
        assertTrue(v.expectedUnitMargin() > 0);
        assertTrue(v.afterTaxMarginFraction() >= POLICY.minAfterTaxMarginFraction());
        assertEquals(2, v.sources().size());
        assertEquals(400, v.volume());
    }

    @Test
    void missingSingleStaleDisagreeingLowVolumeAndEnrichedVariantNeverTrade() {
        PriceBook b = new PriceBook();
        assertEquals("missing_quote", Valuation.evaluate("x", b, NOW, POLICY, FEES).reason());
        b.record(q("x","bazaar",110,100,500,NOW));
        assertEquals("needs_two_independent_sources", Valuation.evaluate("x", b, NOW, POLICY, FEES).reason());
        PriceBook stale = new PriceBook();
        stale.record(q("x","a",110,100,500,NOW-POLICY.maxAgeMs()-1)); stale.record(q("x","b",110,100,500,NOW));
        assertEquals("stale_quote", Valuation.evaluate("x", stale, NOW, POLICY, FEES).reason());
        PriceBook disagree = new PriceBook();
        disagree.record(q("x","a",110,100,500,NOW)); disagree.record(q("x","b",110,120,500,NOW));
        assertEquals("price_source_disagreement", Valuation.evaluate("x", disagree, NOW, POLICY, FEES).reason());
        PriceBook thin = new PriceBook();
        thin.record(q("x","a",110,100,50,NOW)); thin.record(q("x","b",110,100,60,NOW));
        assertEquals("low_volume", Valuation.evaluate("x", thin, NOW, POLICY, FEES).reason());
        b.record(q("x","independent",100,100,500,NOW));
        assertFalse(Valuation.evaluate("x [ENCHANTED]", b, NOW, POLICY, FEES).tradable(), "enriched variant needs its own fingerprint quotes");
    }

    @Test
    void feeBoundariesZeroMarginAndMinimumMarginPolicyBlockTrade() {
        PriceBook flat = new PriceBook();
        flat.record(q("x","a",100,100,500,NOW)); flat.record(q("x","b",100,100,500,NOW));
        assertEquals("non_positive_after_tax_margin", Valuation.evaluate("x", flat, NOW, POLICY, FEES).reason());
        FeeModel zero = new FeeModel(0,0,0);
        Valuation noMargin = Valuation.evaluate("x", flat, NOW, POLICY, zero);
        assertFalse(noMargin.tradable(), "zero margin boundary is not tradable");
        assertEquals("non_positive_after_tax_margin", noMargin.reason());
        PriceBook good = new PriceBook();
        good.record(q("x","a",102,100,500,NOW)); good.record(q("x","b",102,100,500,NOW));
        Valuation small = Valuation.evaluate("x", good, NOW, new Valuation.Policy(30*60_000L,.02,100,.05), FEES);
        assertEquals("below_min_margin", small.reason());
        assertFalse(small.tradable());
        assertEquals(100*(1-FEES.bazaarSalesTaxFraction()), FEES.bazaarNet(100,1), 1e-9);
        assertEquals(100 - 100*FEES.auctionListingFeeFraction() - 100*FEES.auctionClaimTaxFraction(), FEES.auctionNet(100,100), 1e-9);
    }
}
