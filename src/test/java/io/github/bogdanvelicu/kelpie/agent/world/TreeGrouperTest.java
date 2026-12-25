package io.github.bogdanvelicu.kelpie.agent.world;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TreeGrouperTest {
    private static final long T = 1_800_000_000_000L;

    private static ResourceNode log(int x, int y, int z, String species, boolean hazard, boolean contested, boolean accessible) {
        return new ResourceNode(x, y, z, ResourceNode.Kind.TREE_LOG, species, true, accessible, hazard, contested, T, 0.8f);
    }

    @Test
    void connectedLogsFormTreesAndTinyPilesAreFlaggedNonTargetable() {
        List<ResourceNode> nodes = new ArrayList<>();
        // normal oak tree, 4 connected logs
        nodes.add(log(0,64,0,"OAK",false,false,true));
        nodes.add(log(0,65,0,"OAK",false,false,true));
        nodes.add(log(0,66,0,"OAK",false,false,true));
        nodes.add(log(0,67,0,"OAK",false,false,true));
        // branching birch, 3 logs connected horizontally + vertically
        nodes.add(log(5,64,5,"BIRCH",false,false,true));
        nodes.add(log(5,65,5,"BIRCH",false,false,true));
        nodes.add(log(6,65,5,"BIRCH",false,false,true));
        // tiny pile
        nodes.add(log(10,64,10,"OAK",false,false,true));
        // hazardous tree
        nodes.add(log(15,64,15,"DARK_OAK",true,false,true));
        nodes.add(log(15,65,15,"DARK_OAK",true,false,true));
        nodes.add(log(15,66,15,"DARK_OAK",true,false,true));
        // contested tree
        nodes.add(log(20,64,20,"OAK",false,true,true));
        nodes.add(log(20,65,20,"OAK",false,true,true));
        nodes.add(log(20,66,20,"OAK",false,true,true));

        List<TreeGrouper.TreeResource> trees = TreeGrouper.group(nodes);
        assertEquals(5, trees.size());
        List<TreeGrouper.TreeResource> safe = trees.stream().filter(TreeGrouper.TreeResource::safeHarvestable).toList();
        assertEquals(2, safe.size());
        TreeGrouper.TreeResource oak = trees.stream().filter(t -> t.species().equals("OAK") && !t.contested() && !t.tinyPile()).findFirst().orElseThrow();
        assertEquals(4, oak.logCount());
        assertEquals(2, oak.trunk().size(), "lowest two levels form trunk/work positions");
        assertEquals(oak.trunk(), oak.workPositions());
        assertEquals(0.8f, oak.confidence(), 0.0001);
        assertEquals(T, oak.observedAtMs());
        assertTrue(oak.estimatedChopSeconds() > 0);
        TreeGrouper.TreeResource birch = trees.stream().filter(t -> t.species().equals("BIRCH")).findFirst().orElseThrow();
        assertEquals(3, birch.logCount(), "branching connected logs are one tree");
        assertTrue(birch.safeHarvestable());
        TreeGrouper.TreeResource pile = trees.stream().filter(t -> t.tinyPile()).findFirst().orElseThrow();
        assertEquals(1, pile.logCount());
        assertFalse(pile.safeHarvestable());
        TreeGrouper.TreeResource hazard = trees.stream().filter(TreeGrouper.TreeResource::hazard).findFirst().orElseThrow();
        assertFalse(hazard.safeHarvestable());
        assertTrue(hazard.accessible(), "accessibility and hazard are independent flags; safeHarvestable stays false");
        TreeGrouper.TreeResource contested = trees.stream().filter(TreeGrouper.TreeResource::contested).findFirst().orElseThrow();
        assertFalse(contested.safeHarvestable());
    }

    @Test
    void inaccessibleOrUnobservedLogsNeverBecomeSafeTargetsAndGroupingIsDeterministic() {
        List<ResourceNode> nodes = List.of(log(1,64,1,"OAK",false,false,false),
                new ResourceNode(2,64,1,ResourceNode.Kind.TREE_LOG,"OAK",false,true,false,false,T,0.8f),
                log(3,64,3,"OAK",false,false,true), log(3,65,3,"OAK",false,false,true), log(3,66,3,"OAK",false,false,true));
        List<TreeGrouper.TreeResource> a = TreeGrouper.group(nodes);
        List<TreeGrouper.TreeResource> b = TreeGrouper.group(nodes);
        assertEquals(a, b);
        assertEquals(2, a.size(), "unobserved log excluded; inaccessible single log grouped but unsafe");
        assertEquals(1, a.stream().filter(TreeGrouper.TreeResource::safeHarvestable).count());
        assertTrue(TreeGrouper.group(List.of()).isEmpty());
    }
}
