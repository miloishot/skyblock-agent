package io.github.bogdanvelicu.kelpie.agent.workflow;

import io.github.bogdanvelicu.kelpie.agent.knowledge.ToolStats;
import io.github.bogdanvelicu.kelpie.agent.movement.ToolSelector;
import io.github.bogdanvelicu.kelpie.agent.world.ResourceNode;
import io.github.bogdanvelicu.kelpie.agent.world.TreeGrouper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TreeHarvestWorkflowTest {
    private static final long T = 1_800_000_000_000L;

    private static TreeGrouper.TreeResource tree(boolean hazard, boolean contested, int logs) {
        List<ResourceNode> nodes = new ArrayList<>();
        for (int i = 0; i < logs; i++) nodes.add(new ResourceNode(0, 64 + i, 0, ResourceNode.Kind.TREE_LOG, "OAK", true, true, hazard, contested, T, 0.9f));
        return TreeGrouper.group(nodes).get(0);
    }

    private static ToolStats axe(boolean throwing, boolean known, String name, int slot) {
        return new ToolStats(slot, name, "id_" + slot, true, known, 3, 1.2, 1.1, throwing, throwing, "None", 100);
    }

    private static TreeHarvestWorkflow.Input input(String scope, TreeGrouper.TreeResource tree, ToolSelector.Selection tool,
                                                   boolean loreChanged, boolean treePresent, int logsRemaining, int harvest,
                                                   int cooldown, boolean full, boolean unsafe, boolean inRange, boolean aimed,
                                                   boolean drops) {
        return new TreeHarvestWorkflow.Input(scope, tree, tool, loreChanged, treePresent, logsRemaining, harvest, cooldown,
                full, unsafe, inRange, aimed, drops);
    }

    @Test
    void hubNeverThrowsOrAppliesParkEnthusiastBonus() {
        TreeGrouper.TreeResource t = tree(false, false, 3);
        ToolSelector.Selection tool = new ToolSelector.Selection(axe(true, true, "Treecapitator-like", 0), true, List.of(), "fixture");
        TreeHarvestWorkflow.Decision d = TreeHarvestWorkflow.decide(input("hub", t, tool, false, true, 3, 0, 0, false, false, true, true, false));
        assertEquals(TreeHarvestWorkflow.Action.SWING, d.action());
        assertFalse(d.throwUsed());
        assertFalse(d.parkEnthusiastBonusApplied());
    }

    @Test
    void foragingScopesThrowOnlyWhenAimedInRangeVerifiedOffCooldownAndNoDoubleUse() {
        TreeGrouper.TreeResource t = tree(false, false, 3);
        ToolSelector.Selection tool = new ToolSelector.Selection(axe(true, true, "Arbitrary Foraging Axe", 0), true, List.of(), "fixture");
        for (String scope : List.of("park", "galatea", "foraging_islands", "the_park")) {
            TreeHarvestWorkflow.Decision throwD = TreeHarvestWorkflow.decide(input(scope, t, tool, false, true, 3, 0, 0, false, false, true, true, false));
            assertEquals(TreeHarvestWorkflow.Action.THROW_AXE, throwD.action(), scope);
            assertTrue(throwD.throwUsed());
            assertFalse(throwD.parkEnthusiastBonusApplied(), "never assume Park Enthusiast bonus");
            assertEquals(20, throwD.nextCooldownTicks());
            int cooldown = throwD.nextCooldownTicks();
            int ticks = 0;
            while (cooldown > 0) {
                TreeHarvestWorkflow.Decision swing = TreeHarvestWorkflow.decide(input(scope, t, tool, false, true, 3, 0,
                        cooldown, false, false, true, true, false));
                assertEquals(TreeHarvestWorkflow.Action.SWING, swing.action());
                assertFalse(swing.throwUsed(), "cooldown must prevent double-use");
                assertEquals(cooldown - 1, swing.nextCooldownTicks(), "cooldown decremented exactly once");
                cooldown = swing.nextCooldownTicks();
                ticks++;
            }
            assertEquals(20, ticks);
            assertEquals(TreeHarvestWorkflow.Action.THROW_AXE, TreeHarvestWorkflow.decide(input(scope, t, tool, false, true,
                    3, 0, 0, false, false, true, true, false)).action(), "eligible again after 20 ticks");
        }
        assertEquals(TreeHarvestWorkflow.Action.AIM, TreeHarvestWorkflow.decide(input("park", t, tool, false, true, 3, 0, 0, false, false, true, false, false)).action());
        assertEquals(TreeHarvestWorkflow.Action.WALK_TO_WORKSPOT, TreeHarvestWorkflow.decide(input("park", t, tool, false, true, 3, 0, 0, false, false, false, true, false)).action());
    }

    @Test
    void fallbackKnownAxeOrChangedLoreDisablesThrowButCanStillSwingBaseline() {
        TreeGrouper.TreeResource t = tree(false, false, 3);
        ToolStats unknown = ToolStats.unknownAxe(0, "Toil Treecapitator", "guess", 50);
        ToolSelector.Selection fallback = ToolSelector.select(List.of(unknown));
        TreeHarvestWorkflow.Decision d = TreeHarvestWorkflow.decide(input("park", t, fallback, false, true, 3, 0, 0, false, false, true, true, false));
        assertEquals(TreeHarvestWorkflow.Action.SWING, d.action());
        assertFalse(d.throwUsed());
        assertTrue(d.reason().contains("stats_unverified"));
        ToolSelector.Selection verified = new ToolSelector.Selection(axe(true, true, "Axe", 0), true, List.of(), "fixture");
        TreeHarvestWorkflow.Decision lore = TreeHarvestWorkflow.decide(input("park", t, verified, true, true, 3, 0, 0, false, false, true, true, false));
        assertEquals(TreeHarvestWorkflow.Action.SWING, lore.action());
        assertFalse(lore.throwUsed());
        assertTrue(lore.reason().contains("lore_changed"));
        TreeHarvestWorkflow.Decision stop = TreeHarvestWorkflow.decide(input("park", t, ToolSelector.select(List.of()),
                false, true, 3, 0, 0, false, false, true, true, false));
        assertEquals(TreeHarvestWorkflow.Action.STOP, stop.action());
        assertEquals("no_axe_stop", stop.reason());
    }

    @Test
    void harvestMustBeVerifiedAndDisappearingOrFullUnsafeStateStops() {
        TreeGrouper.TreeResource t = tree(false, false, 3);
        ToolSelector.Selection tool = new ToolSelector.Selection(axe(false, true, "Axe", 0), true, List.of(), "fixture");
        TreeHarvestWorkflow.Decision vanished = TreeHarvestWorkflow.decide(input("park", t, tool, false, false, 3, 0, 0, false, false, true, true, false));
        assertEquals(TreeHarvestWorkflow.Action.STOP, vanished.action());
        assertEquals("tree_disappeared_before_verified_harvest", vanished.reason());
        TreeHarvestWorkflow.Decision finish = TreeHarvestWorkflow.decide(input("park", t, tool, false, false, 0, 3, 0, false, false, true, true, false));
        assertEquals(TreeHarvestWorkflow.Action.FINISH, finish.action());
        assertEquals("harvest_verified", finish.reason());
        TreeHarvestWorkflow.Decision collect = TreeHarvestWorkflow.decide(input("park", t, tool, false, true, 0, 2, 0, false, false, true, true, true));
        assertEquals(TreeHarvestWorkflow.Action.COLLECT_DROP, collect.action());
        TreeHarvestWorkflow.Decision full = TreeHarvestWorkflow.decide(input("park", t, tool, false, true, 3, 0, 0, true, false, true, true, false));
        assertEquals(TreeHarvestWorkflow.Action.STOP, full.action());
        assertEquals("drops_full_stop", full.reason());
        TreeHarvestWorkflow.Decision unsafe = TreeHarvestWorkflow.decide(input("park", t, tool, false, true, 3, 0, 0, false, true, true, true, false));
        assertEquals(TreeHarvestWorkflow.Action.STOP, unsafe.action());
        assertEquals("unsafe_location_stop", unsafe.reason());
        TreeGrouper.TreeResource hazard = tree(true, false, 3);
        TreeHarvestWorkflow.Decision hazardSwing = TreeHarvestWorkflow.decide(input("park", hazard,
                new ToolSelector.Selection(axe(true, true, "Axe", 0), true, List.of(), "fixture"), false, true, 3, 0, 0,
                false, false, true, true, false));
        assertEquals(TreeHarvestWorkflow.Action.SWING, hazardSwing.action(), "hazard tree never eligible for sweep throw");
        assertFalse(hazardSwing.throwUsed());
    }
}
