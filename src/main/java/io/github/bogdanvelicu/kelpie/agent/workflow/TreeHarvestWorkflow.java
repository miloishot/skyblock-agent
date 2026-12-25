package io.github.bogdanvelicu.kelpie.agent.workflow;

import io.github.bogdanvelicu.kelpie.agent.knowledge.ToolStats;
import io.github.bogdanvelicu.kelpie.agent.movement.ToolSelector;
import io.github.bogdanvelicu.kelpie.agent.world.TreeGrouper;

import java.util.Locale;
import java.util.Set;

/**
 * Pure decision policy for tree harvesting. Actual Kelpie input/path execution belongs to a future routine adapter.
 * Policy gates every step: safe observed tree, usable axe/fallback, precise aim, harvest verification and Foraging-only
 * Throwing Axe eligibility. No Park Enthusiast bonus is ever assumed. Cooldown is decremented exactly once per tick and
 * the caller feeds back {@link Decision#nextCooldownTicks()}.
 */
public final class TreeHarvestWorkflow {
    public enum Action { WALK_TO_WORKSPOT, AIM, SWING, COLLECT_DROP, THROW_AXE, FINISH, STOP }
    private static final Set<String> FORAGING_SCOPES = Set.of("foraging_islands", "the_park", "park", "galatea");
    public static final int THROW_COOLDOWN_TICKS = 20;

    public record Input(String worldScope, TreeGrouper.TreeResource tree, ToolSelector.Selection tool, boolean loreChanged,
                        boolean treePresent, int logsRemaining, int harvestsVerified, int cooldownTicks, boolean inventoryFull,
                        boolean unsafe, boolean inRange, boolean aimed, boolean dropsOnGround) {
        public Input {
            worldScope = worldScope == null ? "" : worldScope;
        }
    }

    public record Decision(Action action, String reason, boolean throwUsed, boolean parkEnthusiastBonusApplied,
                           int nextCooldownTicks) {
    }

    private TreeHarvestWorkflow() {
    }

    public static Decision decide(Input in) {
        int nextCooldown = Math.max(0, in.cooldownTicks() - 1);
        if (in.unsafe()) return new Decision(Action.STOP, "unsafe_location_stop", false, false, nextCooldown);
        if (in.inventoryFull()) return new Decision(Action.STOP, "drops_full_stop", false, false, nextCooldown);
        if (in.tool() == null || !in.tool().hasTool()) return new Decision(Action.STOP, "no_axe_stop", false, false, nextCooldown);
        ToolStats tool = in.tool().tool();
        if (!tool.usable()) return new Decision(Action.STOP, "broken_axe_stop", false, false, nextCooldown);
        boolean verified = in.tool().verifiedStats() && tool.statsKnown() && !in.loreChanged();
        if (!in.treePresent()) {
            if (in.logsRemaining() > 0 && in.harvestsVerified() == 0)
                return new Decision(Action.STOP, "tree_disappeared_before_verified_harvest", false, false, nextCooldown);
            if (in.dropsOnGround()) return new Decision(Action.COLLECT_DROP, "collect_verified_drops", false, false, nextCooldown);
            return in.harvestsVerified() > 0
                    ? new Decision(Action.FINISH, "harvest_verified", false, false, nextCooldown)
                    : new Decision(Action.STOP, "tree_gone_no_verified_harvest", false, false, nextCooldown);
        }
        if (in.logsRemaining() <= 0) {
            return in.dropsOnGround() ? new Decision(Action.COLLECT_DROP, "logs_broken_collect_drop", false, false, nextCooldown)
                    : in.harvestsVerified() > 0 ? new Decision(Action.FINISH, "harvest_verified", false, false, nextCooldown)
                    : new Decision(Action.STOP, "no_harvest_verified_stop", false, false, nextCooldown);
        }
        if (!in.inRange()) return new Decision(Action.WALK_TO_WORKSPOT, "move_to_work_position", false, false, nextCooldown);
        if (!in.aimed()) return new Decision(Action.AIM, "aim_precisely_at_trunk", false, false, nextCooldown);
        if (verified && tool.throwingAxeAbility() && in.cooldownTicks() <= 0 && in.tree() != null
                && in.tree().safeHarvestable() && !in.tree().tinyPile()
                && FORAGING_SCOPES.contains(in.worldScope().toLowerCase(Locale.ROOT))) {
            return new Decision(Action.THROW_AXE, "foraging_only_throwing_axe_eligible_no_park_bonus", true, false,
                    THROW_COOLDOWN_TICKS);
        }
        String why = in.loreChanged() ? "lore_changed_throw_disabled_swing_baseline"
                : !verified ? "stats_unverified_throw_disabled_swing_known_axe"
                : in.cooldownTicks() > 0 ? "cooldown_active_swing" : "swing_precise_axe";
        return new Decision(Action.SWING, why, false, false, nextCooldown);
    }
}
