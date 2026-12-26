package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BuilderRulerModelTest {
    private static final class W implements BuilderRulerModel.World, BuilderRulerModel.NamedWorld {
        final Map<String,String> blocks = new HashMap<>();
        public boolean replaceable(int x,int y,int z){ return !blocks.containsKey(k(x,y,z)); }
        public boolean blockAt(int x,int y,int z,String id){ return id.equals(blocks.get(k(x,y,z))); }
        public String idAt(int x,int y,int z){ return blocks.get(k(x,y,z)); }
        static String k(int x,int y,int z){ return x+","+y+","+z; }
    }
    @Test void topFacePlacementMakesHorizontalLineInFacingAtClickedLayer() {
        W w = new W();
        var p = BuilderRulerModel.planPlacement("minecraft:soul_sand", 0,0,0, BuilderRulerModel.ClickFace.TOP, BuilderRulerModel.Facing.EAST, 5, 2, 2, w);
        assertTrue(p.accepted()); assertEquals(4,p.fills().size()); assertEquals(2,p.inventoryUsed()); assertEquals(2,p.storageUsed());
        assertEquals(new BuilderRulerModel.Target(1,0,0,"minecraft:soul_sand"), p.fills().get(0));
        assertEquals(new BuilderRulerModel.Target(4,0,0,"minecraft:soul_sand"), p.fills().get(3));
        assertEquals("supply_limited_line", p.reason()); // 4 supply < 5 requested
        assertEquals(4,p.fills().size());
    }
    @Test void rangeIsCappedAt241AndSideClickRejected() {
        W w = new W();
        var p = BuilderRulerModel.planPlacement("minecraft:dirt",0,64,0, BuilderRulerModel.ClickFace.TOP, BuilderRulerModel.Facing.WEST,500,241,0,w);
        assertTrue(p.accepted()); assertEquals(241,p.fills().size()); assertEquals(241,p.cappedRequest()); assertEquals("capped_at_241",p.reason()); assertEquals(-241,p.fills().get(240).x());
        var bad = BuilderRulerModel.planPlacement("minecraft:dirt",0,64,0, BuilderRulerModel.ClickFace.NORTH, BuilderRulerModel.Facing.WEST,3,5,0,w);
        assertFalse(bad.accepted()); assertEquals("requires_clicked_top_face",bad.reason());
    }
    @Test void placementStopsBeforeObstacleAndFailsIfFirstCellBlocked() {
        W w = new W(); w.blocks.put(W.k(3,0,0),"minecraft:stone");
        var p = BuilderRulerModel.planPlacement("minecraft:dirt",0,0,0, BuilderRulerModel.ClickFace.TOP, BuilderRulerModel.Facing.EAST,8,10,0,w);
        assertTrue(p.accepted()); assertEquals(2,p.fills().size()); assertEquals("line_stopped_at_obstacle",p.reason());
        W b = new W(); b.blocks.put(W.k(1,0,0),"minecraft:stone");
        var fail = BuilderRulerModel.planPlacement("minecraft:dirt",0,0,0, BuilderRulerModel.ClickFace.TOP, BuilderRulerModel.Facing.EAST,8,10,0,b);
        assertFalse(fail.accepted()); assertTrue(fail.fills().isEmpty()); assertEquals("line_blocked_at_first_cell",fail.reason());
    }
    @Test void organisedBuilderCollectsForwardContiguousRunOnly() {
        W w = new W(); for(int x=0;x<=5;x++) w.blocks.put(W.k(x,0,0), x<4?"minecraft:dirt":"minecraft:stone");
        var c = BuilderRulerModel.planCollect(0,0,0,BuilderRulerModel.Facing.EAST,241,w);
        assertEquals(4,c.blocks().size()); assertTrue(c.stoppedAtObstacle()); assertEquals("line_collect_stopped_at_different_block",c.reason());
        var limited = BuilderRulerModel.planCollect(0,0,0,BuilderRulerModel.Facing.EAST,2,w); assertEquals(2,limited.blocks().size());
        var air = BuilderRulerModel.planCollect(0,1,0,BuilderRulerModel.Facing.EAST,10,w); assertEquals("clicked_block_air",air.reason()); assertTrue(air.blocks().isEmpty());
        var gap = BuilderRulerModel.planCollect(0,0,0,BuilderRulerModel.Facing.EAST,6,w); assertEquals(4,gap.blocks().size());
    }
    @Test void infiniDirtWandInsideRulerFundsOnlyRemainderAtOneCoinPerDirt() {
        W w=new W();
        var funded=BuilderRulerModel.planPlacementWithInfiniDirt("minecraft:dirt",0,0,0,BuilderRulerModel.ClickFace.TOP,BuilderRulerModel.Facing.EAST,3,0,0,true,5,w);
        assertTrue(funded.placement().accepted()); assertEquals(3,funded.placement().fills().size()); assertEquals(3,funded.coinsUsed()); assertEquals(2,funded.purseAfter()); assertTrue(funded.infiniDirtSupplied());
        assertEquals("infini_dirt_funded_line",funded.placement().reason()); assertEquals(0,funded.placement().inventoryUsed()); assertEquals(0,funded.placement().storageUsed());
        var mixed=BuilderRulerModel.planPlacementWithInfiniDirt("minecraft:dirt",0,0,0,BuilderRulerModel.ClickFace.TOP,BuilderRulerModel.Facing.EAST,5,2,1,true,5,w);
        assertEquals(5,mixed.placement().fills().size()); assertEquals(2,mixed.placement().inventoryUsed()); assertEquals(1,mixed.placement().storageUsed()); assertEquals(2,mixed.coinsUsed()); assertEquals(3,mixed.purseAfter());
        var noWand=BuilderRulerModel.planPlacementWithInfiniDirt("minecraft:dirt",0,0,0,BuilderRulerModel.ClickFace.TOP,BuilderRulerModel.Facing.EAST,3,0,0,false,5,w); assertFalse(noWand.placement().accepted());
        var sand=BuilderRulerModel.planPlacementWithInfiniDirt("minecraft:soul_sand",0,0,0,BuilderRulerModel.ClickFace.TOP,BuilderRulerModel.Facing.EAST,3,0,0,true,5,w); assertFalse(sand.placement().accepted());
    }
}
