package io.github.bogdanvelicu.kelpie.agent.world;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoverageRouteSynthesizerTest {
    private static final long T = 1_800_000_000_000L;
    private static final CoverageRouteSynthesizer.RouteRequest REQ = new CoverageRouteSynthesizer.RouteRequest(
            0, 64, 0, 12, 5000, 20, 10, 4, 200, 8);

    private static TreeGrouper.TreeResource tree(int x, int z, int logs, String species, boolean hazard, boolean contested) {
        List<ResourceNode> nodes = new ArrayList<>();
        for (int i = 0; i < logs; i++) {
            nodes.add(new ResourceNode(x, 64 + i, z, ResourceNode.Kind.TREE_LOG, species, true, true, hazard, contested, T, 0.9f));
        }
        return TreeGrouper.group(nodes).get(0);
    }

    private static List<TreeGrouper.TreeResource> denseAndScattered() {
        return List.of(
                tree(10, 0, 6, "OAK", false, false),
                tree(12, 0, 6, "OAK", false, false),
                tree(14, 0, 6, "OAK", false, false),
                tree(0, 5, 3, "OAK", false, false),
                tree(-8, 0, 3, "BIRCH", false, false),
                tree(0, -9, 3, "BIRCH", false, false));
    }

    @Test
    void denseGroveIsPreferredAndRouteTravelBeatsNaiveNearest() {
        List<TreeGrouper.TreeResource> trees = denseAndScattered();
        RoutePlan beam = CoverageRouteSynthesizer.synthesize(trees, REQ);
        RoutePlan naive = CoverageRouteSynthesizer.naiveNearest(trees, REQ);
        assertTrue(beam.targetReached());
        assertEquals(12, beam.expectedYield());
        assertEquals(2, beam.stops().size());
        assertTrue(beam.stops().stream().allMatch(s -> s.x() >= 10), "selected dense grove, not nearest scattered trap");
        assertTrue(beam.totalTravelTicks() < naive.totalTravelTicks(),
                "beam travel " + beam.totalTravelTicks() + " should beat naive " + naive.totalTravelTicks());
        assertEquals(beam.totalTicks(), beam.totalTravelTicks() + beam.totalServiceTicks() + beam.totalWaitTicks());
        assertTrue(beam.totalTicks() <= REQ.timeBudgetTicks());
        assertTrue(beam.explanation().contains("zero cloud calls"));
        assertTrue(beam.explanation().contains("target 12 reached=true"));
        assertEquals(beam, CoverageRouteSynthesizer.synthesize(trees, REQ), "deterministic");
    }

    @Test
    void yieldTargetStopsEarlyAndTightBudgetShrinksScope() {
        List<TreeGrouper.TreeResource> trees = denseAndScattered();
        CoverageRouteSynthesizer.RouteRequest one = new CoverageRouteSynthesizer.RouteRequest(0, 64, 0, 6, 5000, 20, 10, 4, 200, 8);
        RoutePlan first = CoverageRouteSynthesizer.synthesize(trees, one);
        assertEquals(1, first.stops().size());
        assertEquals(6, first.expectedYield());
        assertTrue(first.targetReached());
        CoverageRouteSynthesizer.RouteRequest tight = new CoverageRouteSynthesizer.RouteRequest(0, 64, 0, 6, 60, 20, 10, 4, 200, 8);
        RoutePlan none = CoverageRouteSynthesizer.synthesize(trees, tight);
        assertTrue(none.stops().isEmpty());
        assertFalse(none.targetReached());
        assertEquals(200, none.nextRetryTicks());
        assertTrue(none.explanation().contains("budget"));
    }

    @Test
    void hazardContestedUnsafeExcludedAndReplanReroutesWhenNodeVanishes() {
        TreeGrouper.TreeResource safeA = tree(5, 0, 3, "OAK", false, false);
        TreeGrouper.TreeResource safeB = tree(7, 0, 3, "OAK", false, false);
        TreeGrouper.TreeResource hazard = tree(1, 0, 3, "OAK", true, false);
        TreeGrouper.TreeResource contested = tree(2, 0, 3, "OAK", false, true);
        List<TreeGrouper.TreeResource> all = List.of(safeA, safeB, hazard, contested);
        RoutePlan plan = CoverageRouteSynthesizer.synthesize(all, new CoverageRouteSynthesizer.RouteRequest(0, 64, 0, 6, 1000, 20, 10, 4, 200, 8));
        assertEquals(2, plan.stops().size());
        assertTrue(plan.stops().stream().noneMatch(s -> s.treeId().equals(hazard.id()) || s.treeId().equals(contested.id())));
        // SafeA vanished; replan from its former position with one tree's yield already collected.
        RoutePlan replan = CoverageRouteSynthesizer.replan(List.of(safeB, hazard, contested),
                new CoverageRouteSynthesizer.RouteRequest(0, 64, 0, 6, 1000, 20, 10, 4, 200, 8), 5.5, 0.5, 3);
        assertEquals(1, replan.stops().size());
        assertEquals(safeB.id(), replan.stops().get(0).treeId());
        assertTrue(replan.explanation().startsWith("replan:"));
        RoutePlan wait = CoverageRouteSynthesizer.replan(List.of(hazard, contested), REQ, 0, 0, 0);
        assertTrue(wait.stops().isEmpty());
        assertEquals(200, wait.nextRetryTicks());
        assertTrue(wait.explanation().contains("regrowth"));
    }

    @Test
    void allSafeNodesWithinBudgetNeverExceedTimeAndTotalsAreCumulative() {
        List<TreeGrouper.TreeResource> trees = denseAndScattered();
        for (int budget : new int[] {50, 150, 300, 600}) {
            CoverageRouteSynthesizer.RouteRequest r = new CoverageRouteSynthesizer.RouteRequest(0, 64, 0, 99, budget, 20, 10, 4, 200, 8);
            RoutePlan p = CoverageRouteSynthesizer.synthesize(trees, r);
            assertTrue(p.totalTicks() <= budget);
            int prev = 0;
            for (RoutePlan.Stop s : p.stops()) {
                assertTrue(s.cumulativeTicks() > prev);
                prev = s.cumulativeTicks();
            }
            if (p.stops().isEmpty()) assertEquals(200, p.nextRetryTicks());
        }
    }
}
