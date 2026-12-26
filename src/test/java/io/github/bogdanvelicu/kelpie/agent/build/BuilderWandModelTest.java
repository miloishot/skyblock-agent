package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BuilderWandModelTest {
    private static final class Grid implements BuilderWandModel.World {
        final Set<String> dirt = new HashSet<>();
        Grid add(int x,int y,int z){ dirt.add(x+","+y+","+z); return this; }
        public boolean sameType(int x,int y,int z,String id){ return id.equals("minecraft:dirt") && dirt.contains(x+","+y+","+z); }
        public boolean air(int x,int y,int z){ return !dirt.contains(x+","+y+","+z); }
    }
    @Test
    void connectedRowOnEastFaceExtendsOneParallelRowInventoryFirstThenStorage() {
        Grid g=new Grid(); for(int z=0;z<5;z++) g.add(0,0,z);
        BuilderWandModel.Plan p=BuilderWandModel.plan("minecraft:dirt",0,0,0,BuilderWandModel.Face.EAST,3,10,g);
        assertTrue(p.filled()); assertEquals(5,p.connectedSeedBlocks()); assertEquals(5,p.fills().size());
        assertEquals(Set.of("1,0,0","1,0,1","1,0,2","1,0,3","1,0,4"), p.fills().stream().map(t->t.x()+","+t.y()+","+t.z()).collect(java.util.stream.Collectors.toSet()));
        assertEquals(3,p.inventoryUsed()); assertEquals(2,p.storageUsed());
        assertEquals(p.fills().reversed(),BuilderWandModel.undoTargets(p));
    }
    @Test
    void disconnectedFacesOrOccupiedFrontAreNotExtendedAndUnknownOriginFailsClosed() {
        Grid g=new Grid(); g.add(0,0,0); // only origin; x+1 is normal direction, not in the YZ seed plane
        BuilderWandModel.Plan p=BuilderWandModel.plan("minecraft:dirt",0,0,0,BuilderWandModel.Face.EAST,64,0,g);
        assertEquals(1,p.fills().size()); assertEquals(new BuilderWandModel.Target(1,0,0),p.fills().get(0));
        Grid blocked=new Grid(); blocked.add(0,0,0).add(1,0,0); blocked.add(0,0,1); blocked.add(1,0,1);
        BuilderWandModel.Plan q=BuilderWandModel.plan("minecraft:dirt",0,0,0,BuilderWandModel.Face.EAST,64,0,blocked);
        // neighbor (0,0,1) + east (1,0,1) is occupied so it never joins the connected seed; only origin extends into occupied x1 -> no fill.
        assertFalse(q.filled()); assertEquals("no_air_faces_to_extend",q.reason());
        assertEquals("clicked_block_not_target_type",BuilderWandModel.plan("minecraft:dirt",9,9,9,BuilderWandModel.Face.EAST,64,0,g).reason());
        assertEquals("no_blocks_in_inventory_or_wand_storage",BuilderWandModel.plan("minecraft:dirt",0,0,0,BuilderWandModel.Face.EAST,0,0,g).reason());
    }
    @Test
    void over241RefusesWholeUseInsteadOfPlacingPrefix() {
        Grid g=new Grid(); for(int z=0;z<300;z++) g.add(0,0,z);
        BuilderWandModel.Plan p=BuilderWandModel.plan("minecraft:dirt",0,0,0,BuilderWandModel.Face.EAST,300,0,g);
        assertFalse(p.filled()); assertEquals(0,p.inventoryUsed()); assertEquals(0,p.storageUsed());
        assertEquals("exceeds_241_limit:300/241", p.reason());
    }
}
