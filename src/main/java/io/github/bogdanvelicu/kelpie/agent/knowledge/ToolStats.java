package io.github.bogdanvelicu.kelpie.agent.knowledge;

/**
 * Verified tool facts for selection. Unknown stats are represented explicitly (statsKnown=false) and never used to
 * invent a rate; names/ids are parameters, never hardcoded to a specific axe item.
 */
public record ToolStats(int slot, String itemName, String skyblockId, boolean axe, boolean statsKnown,
                        double baseLogsPerSecond, double efficiencyMultiplier, double hasteMultiplier,
                        boolean sweepEnchant, boolean throwingAxeAbility, String reforge, int durabilityRemaining) {
    public ToolStats {
        itemName = itemName == null ? "" : itemName;
        skyblockId = skyblockId == null ? "" : skyblockId;
        reforge = reforge == null ? "" : reforge;
        if (!Double.isFinite(baseLogsPerSecond) || baseLogsPerSecond < 0 || !Double.isFinite(efficiencyMultiplier) || efficiencyMultiplier <= 0
                || !Double.isFinite(hasteMultiplier) || hasteMultiplier <= 0) throw new IllegalArgumentException("tool multipliers invalid");
        if (durabilityRemaining < 0) throw new IllegalArgumentException("durability invalid");
    }

    public static ToolStats unknownAxe(int slot, String name, String id, int durability) {
        return new ToolStats(slot, name, id, true, false, 0, 1, 1, false, false, "", durability);
    }

    public boolean usable() {
        return axe && durabilityRemaining > 0;
    }

    /** Only meaningful when statsKnown; unknown stats yield 0 and are never ranked as if verified. */
    public double estimatedLogsPerSecond() {
        if (!statsKnown || !usable() || baseLogsPerSecond <= 0) return 0;
        return baseLogsPerSecond * efficiencyMultiplier * hasteMultiplier * (sweepEnchant ? 1.5 : 1.0);
    }
}
