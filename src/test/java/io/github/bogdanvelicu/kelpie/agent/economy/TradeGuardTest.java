package io.github.bogdanvelicu.kelpie.agent.economy;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TradeGuardTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final FeeModel FEES = FeeModel.configuredDefaults();
    private static final BudgetEnforcer.Policy POLICY = BudgetEnforcer.Policy.balanced();
    private static final Valuation GOOD = new Valuation("ENCHANTED_WHEAT", true, 110, 100, 100.5, 108.9, 8.4, 0.0835, 400, NOW, List.of("a","b"), "tradable_agreed_two_sources");

    @Test
    void budgetAllowsWithinReservePurchaseAndDailyCapsAndPausesOnBadFillsLossOrUnknown() {
        assertTrue(BudgetEnforcer.evaluate(POLICY, 1000, 1000, 0, 0, 0, 200).allowed());
        assertEquals("exceeds_purchase_daily_or_reserve_cap", BudgetEnforcer.evaluate(POLICY, 1000, 1000, 0, 0, 0, 251).reason());
        assertEquals(250, BudgetEnforcer.evaluate(POLICY, 1000, 1000, 0, 0, 0, 251).maxAllowedUsd());
        assertEquals("exceeds_purchase_daily_or_reserve_cap", BudgetEnforcer.evaluate(POLICY, 1000, 1000, 300, 0, 0, 220).reason());
        assertEquals("paused_consecutive_bad_fills", BudgetEnforcer.evaluate(POLICY, 1000, 1000, 0, 0, 2, 10).reason());
        assertEquals("paused_daily_realized_loss", BudgetEnforcer.evaluate(POLICY, 1000, 1000, 0, 0.10, 0, 10).reason());
        assertEquals("unknown_or_invalid_purse_or_cost", BudgetEnforcer.evaluate(POLICY, Double.NaN, 1000, 0, 0, 0, 10).reason());
    }

    @Test
    void flipPlanNeedsTradableTwoSourceValuationAndBudgetAndSpecifiesExitFeesTimestamp() {
        TradePlanner.Plan p = TradePlanner.planFlip(GOOD, NOW, 2, FEES, POLICY, 1000, 1000, 0, 0, 0);
        assertEquals(TradePlanner.Outcome.FLIP, p.outcome());
        assertEquals("bazaar_buy_order_ask", p.buyRoute());
        assertEquals("bazaar_sell_offer_bid", p.sellRoute());
        assertEquals(NOW, p.timestampMs());
        assertEquals(2, p.quantity());
        assertEquals(16.8, p.expectedMarginUsd(), 1e-9);
        assertTrue(p.feesUsd() > 0);
        assertEquals(TradePlanner.Outcome.NO_TRADE, TradePlanner.planFlip(GOOD, NOW, 3, FEES, POLICY, 1000, 1000, 0, 0, 0).outcome());
        assertTrue(TradePlanner.planFlip(GOOD, NOW, 3, FEES, POLICY, 1000, 1000, 0, 0, 0).reason().startsWith("budget:"));
        Valuation bad = new Valuation("x", false, 0,0,0,0,0,0,0,NOW,List.of(),"price_source_disagreement");
        assertEquals("price_source_disagreement", TradePlanner.planFlip(bad, NOW, 1, FEES, POLICY, 1000,1000,0,0,0).reason());
        assertEquals("invalid_quantity", TradePlanner.planFlip(GOOD, NOW, 0, FEES, POLICY, 1000,1000,0,0,0).reason());
    }

    @Test
    void sellExistingPlanAndExecutionGuardRejectPriceSwapQuantityTotalSessionTitleOrItemMismatch() {
        TradePlanner.Plan sell = TradePlanner.planSell(GOOD, NOW, 2, FEES);
        assertEquals(TradePlanner.Outcome.SELL, sell.outcome());
        assertTrue(sell.expectedMarginUsd() < 0, "sell plan reports fees as negative net contribution");
        assertEquals("missing_valuation", TradePlanner.planSell(null, NOW, 1, FEES).reason());
        ExecutionGuard.Intent intent = new ExecutionGuard.Intent("s1","Confirm Purchase","ENCHANTED_WHEAT","fp1",2,100.5,201.0);
        assertTrue(ExecutionGuard.verify(intent, new ExecutionGuard.Screen("s1","Confirm Purchase","ENCHANTED_WHEAT","fp1",2,100.5,201.0)).ok());
        assertEquals("unit_price_mismatch", ExecutionGuard.verify(intent, new ExecutionGuard.Screen("s1","Confirm Purchase","ENCHANTED_WHEAT","fp1",2,120,240)).reason());
        assertEquals("quantity_mismatch", ExecutionGuard.verify(intent, new ExecutionGuard.Screen("s1","Confirm Purchase","ENCHANTED_WHEAT","fp1",3,100.5,301.5)).reason());
        assertEquals("total_mismatch", ExecutionGuard.verify(intent, new ExecutionGuard.Screen("s1","Confirm Purchase","ENCHANTED_WHEAT","fp1",2,100.5,999)).reason());
        assertEquals("session_mismatch", ExecutionGuard.verify(intent, new ExecutionGuard.Screen("s2","Confirm Purchase","ENCHANTED_WHEAT","fp1",2,100.5,201)).reason());
        assertEquals("title_mismatch", ExecutionGuard.verify(intent, new ExecutionGuard.Screen("s1","Bank","ENCHANTED_WHEAT","fp1",2,100.5,201)).reason());
        assertEquals("item_or_fingerprint_mismatch", ExecutionGuard.verify(intent, new ExecutionGuard.Screen("s1","Confirm Purchase","ENCHANTED_WHEAT","fp2",2,100.5,201)).reason());
    }

    @Test
    void directTradeRequestsStayPendingUntilExplicitUserApprovalOrDecline() {
        DirectTradeApproval a = new DirectTradeApproval();
        DirectTradeApproval.Proposal p = new DirectTradeApproval.Proposal("p1","direct_trade","ENCHANTED_WHEAT",64,"other player offers trade");
        assertEquals(DirectTradeApproval.State.PENDING, a.submit(p));
        assertEquals(1, a.pendingCount());
        assertFalse(a.approveByUser("p1", false), "no implicit/automatic approval");
        assertEquals(DirectTradeApproval.State.PENDING, a.state("p1"));
        assertTrue(a.approveByUser("p1", true));
        assertEquals(DirectTradeApproval.State.APPROVED, a.state("p1"));
        assertFalse(a.declineByUser("p1", true), "approved proposal cannot be toggled");
        DirectTradeApproval b = new DirectTradeApproval();
        b.submit(new DirectTradeApproval.Proposal("p2","gift","coins",1000,"gift request"));
        assertTrue(b.declineByUser("p2", true));
        assertEquals(DirectTradeApproval.State.DECLINED, b.state("p2"));
        assertThrows(IllegalArgumentException.class, () -> new DirectTradeApproval.Proposal("p3","giveaway","coins",1,"unsupported"));
    }
}
