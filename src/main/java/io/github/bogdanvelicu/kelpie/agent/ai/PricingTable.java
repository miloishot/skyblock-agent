package io.github.bogdanvelicu.kelpie.agent.ai;

import java.util.Map;

/**
 * Configured per-model prices in USD per million tokens. Default rates are deliberately conservative configuration and
 * must be checked against vendor docs before live use; no network pricing lookup occurs here.
 */
public final class PricingTable {
    public record ModelPrice(double inputPerMillionUsd, double outputPerMillionUsd) {
        public ModelPrice {
            if (!Double.isFinite(inputPerMillionUsd) || inputPerMillionUsd < 0 || !Double.isFinite(outputPerMillionUsd) || outputPerMillionUsd < 0) {
                throw new IllegalArgumentException("price must be finite/non-negative");
            }
        }
    }
    private final Map<String, ModelPrice> prices;
    private final String sourceNote;

    public PricingTable(Map<String, ModelPrice> prices, String sourceNote) {
        this.prices = Map.copyOf(prices);
        this.sourceNote = sourceNote == null ? "" : sourceNote;
    }

    public static PricingTable configuredDefaults() {
        return new PricingTable(Map.of(
                "deepseek-flash", new ModelPrice(0.30, 1.20),
                "jev-1.16.0", new ModelPrice(1.00, 2.00)),
                "conservative-configured-defaults; verify vendor docs before live calls");
    }

    public ModelPrice price(String model) {
        ModelPrice p = prices.get(model);
        if (p == null) throw new AiException(AiException.Kind.DISABLED, "unknown_model_price");
        return p;
    }

    /** Preflight upper-bound cost: input tokens conservatively ceil(chars/4) plus max output tokens. */
    public double maxCost(String model, int inputChars, int maxOutputTokens) {
        ModelPrice p = price(model);
        int inputTokens = Math.max(0, (int) Math.ceil(Math.max(0, inputChars) / 4.0));
        int outputTokens = Math.max(0, maxOutputTokens);
        return cost(p, inputTokens, outputTokens);
    }

    public double actualCost(String model, double inputTokens, double outputTokens) {
        return cost(price(model), Math.max(0, inputTokens), Math.max(0, outputTokens));
    }

    private static double cost(ModelPrice p, double input, double output) {
        return input / 1_000_000.0 * p.inputPerMillionUsd() + output / 1_000_000.0 * p.outputPerMillionUsd();
    }

    public String sourceNote() { return sourceNote; }
}
