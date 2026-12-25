package io.github.bogdanvelicu.kelpie.agent.economy;

/** Configurable fee/tax boundaries in fractions; defaults are explicit placeholders until current Hypixel docs verified. */
public record FeeModel(double bazaarSalesTaxFraction, double auctionListingFeeFraction, double auctionClaimTaxFraction) {
    public FeeModel {
        for (double f : new double[]{bazaarSalesTaxFraction, auctionListingFeeFraction, auctionClaimTaxFraction})
            if (!Double.isFinite(f) || f < 0 || f >= 1) throw new IllegalArgumentException("fee fractions must be in [0,1)");
    }
    public static FeeModel configuredDefaults() { return new FeeModel(0.0125, 0.01, 0.01); }
    public double bazaarNet(double sellPrice, double quantity) { return Math.max(0, sellPrice * quantity) * (1 - bazaarSalesTaxFraction); }
    public double auctionNet(double sellPrice, double listingFeeBase) {
        double gross = Math.max(0, sellPrice);
        return Math.max(0, gross - Math.max(0, listingFeeBase) * auctionListingFeeFraction - gross * auctionClaimTaxFraction);
    }
}
