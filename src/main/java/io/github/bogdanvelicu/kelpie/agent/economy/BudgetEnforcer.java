package io.github.bogdanvelicu.kelpie.agent.economy;

/** Balanced economy purchase caps with fail-closed unknown purse/pause conditions. */
public final class BudgetEnforcer {
    public record Policy(double maxPurchaseFraction, double maxDailyDeploymentFraction, double reserveFraction,
                         int maxConsecutiveBadFills, double dailyRealizedLossStopFraction) {
        public Policy {
            for (double f : new double[]{maxPurchaseFraction, maxDailyDeploymentFraction, reserveFraction, dailyRealizedLossStopFraction})
                if (!Double.isFinite(f) || f < 0 || f > 1) throw new IllegalArgumentException("fractions must be in [0,1]");
            if (reserveFraction + maxPurchaseFraction > 1.000001) throw new IllegalArgumentException("reserve + purchase cap overlap");
            if (maxConsecutiveBadFills < 1) throw new IllegalArgumentException("maxConsecutiveBadFills must be >=1");
        }
        public static Policy balanced() { return new Policy(0.25, 0.50, 0.20, 2, 0.10); }
    }
    public record Decision(boolean allowed, double maxAllowedUsd, String reason) { }
    public static Decision evaluate(Policy p, double purse, double startingDailyLiquid, double deployedToday,
                                    double dailyRealizedLossFraction, int consecutiveBadFills, double costUsd) {
        if (p == null || !Double.isFinite(purse) || purse < 0 || !Double.isFinite(startingDailyLiquid) || startingDailyLiquid < 0
                || !Double.isFinite(deployedToday) || deployedToday < 0 || !Double.isFinite(costUsd) || costUsd <= 0)
            return new Decision(false, 0, "unknown_or_invalid_purse_or_cost");
        if (consecutiveBadFills >= p.maxConsecutiveBadFills()) return new Decision(false, 0, "paused_consecutive_bad_fills");
        if (dailyRealizedLossFraction >= p.dailyRealizedLossStopFraction()) return new Decision(false, 0, "paused_daily_realized_loss");
        double aboveReserve = Math.max(0, purse - purse * p.reserveFraction());
        double perPurchase = purse * p.maxPurchaseFraction();
        double dailyRemaining = Math.max(0, startingDailyLiquid * p.maxDailyDeploymentFraction() - deployedToday);
        double maxAllowed = Math.min(aboveReserve, Math.min(perPurchase, dailyRemaining));
        if (costUsd > maxAllowed + 1e-9) return new Decision(false, maxAllowed, "exceeds_purchase_daily_or_reserve_cap");
        return new Decision(true, maxAllowed, "within_balanced_caps");
    }
}
