package io.github.bogdanvelicu.kelpie.agent.economy;

/** Pure trade intent planner; no order is sent and only valuation-gated liquid Bazaar flip/sell plans exist here. */
public final class TradePlanner {
    public enum Outcome { FLIP, SELL, NO_TRADE }
    public record Plan(Outcome outcome, String itemId, String buyRoute, String sellRoute, long timestampMs, double quantity,
                       double buyUnitPrice, double sellUnitPrice, double feesUsd, double expectedMarginUsd, String reason) { }
    private TradePlanner() { }
    public static Plan planFlip(Valuation v, long nowMs, double quantity, FeeModel fees, BudgetEnforcer.Policy policy,
                                double purse, double startingDailyLiquid, double deployedToday, double dailyLossFraction,
                                int consecutiveBadFills) {
        if (v == null || !v.tradable()) return no(v == null ? "unknown" : v.itemId(), v == null ? "missing_valuation" : v.reason());
        if (!(quantity > 0) || !Double.isFinite(quantity)) return no(v.itemId(), "invalid_quantity");
        double cost = v.buyUnitPrice() * quantity;
        BudgetEnforcer.Decision budget = BudgetEnforcer.evaluate(policy, purse, startingDailyLiquid, deployedToday, dailyLossFraction, consecutiveBadFills, cost);
        if (!budget.allowed()) return no(v.itemId(), "budget:" + budget.reason());
        double feesUsd = Math.max(0, v.bid() * quantity - v.sellUnitPrice() * quantity);
        return new Plan(Outcome.FLIP, v.itemId(), "bazaar_buy_order_ask", "bazaar_sell_offer_bid", nowMs, quantity,
                v.buyUnitPrice(), v.sellUnitPrice(), feesUsd, v.expectedUnitMargin() * quantity, "budget_and_two_source_valuation_passed");
    }
    public static Plan planSell(Valuation v, long nowMs, double quantity, FeeModel fees) {
        if (v == null || v.observedAtMs() <= 0 || v.sources().isEmpty()) return no(v == null ? "unknown" : v.itemId(), "missing_valuation");
        if (!(quantity > 0) || !Double.isFinite(quantity)) return no(v.itemId(), "invalid_quantity");
        double gross = v.bid() * quantity, net = gross * (1 - fees.bazaarSalesTaxFraction());
        return new Plan(Outcome.SELL, v.itemId(), "", "bazaar_sell_offer_bid", nowMs, quantity, 0, v.bid(), gross - net, net - gross, "sell_existing_only");
    }
    private static Plan no(String id, String reason) { return new Plan(Outcome.NO_TRADE, id, "", "", 0, 0, 0, 0, 0, 0, reason); }
}
