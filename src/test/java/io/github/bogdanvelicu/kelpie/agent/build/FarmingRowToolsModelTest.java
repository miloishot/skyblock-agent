package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class FarmingRowToolsModelTest {
    @Test void greatestTillingTillsContiguousApplicableRowAndStopsAtObstacle(){
        Map<String,String> w=new HashMap<>(); for(int x=0;x<=3;x++) w.put(x+",0,0","minecraft:coarse_dirt"); w.put("4,0,0","minecraft:stone");
        FarmingRowToolsModel.TillWorld world=new FarmingRowToolsModel.TillWorld(){
            public boolean tillable(int x,int y,int z){ String s=w.get(x+","+y+","+z); return s!=null&&!s.equals("minecraft:stone"); }
            public String blockAfterTill(int x,int y,int z){ return "minecraft:farmland[moisture=0]"; }
        };
        var r=FarmingRowToolsModel.tillRow(0,0,0,BuilderRulerModel.Facing.EAST,20,world);
        assertEquals(4,r.targets().size()); assertEquals("till_row_stopped_at_obstacle",r.reason()); assertEquals("minecraft:farmland[moisture=0]",r.targets().get(0).blockId());
        var none=FarmingRowToolsModel.tillRow(4,0,0,BuilderRulerModel.Facing.EAST,20,world); assertTrue(none.targets().isEmpty()); assertEquals("clicked_block_not_tillable",none.reason());
    }
    @Test void basketCapsAt250ConsumesSeedsAndStopsAtObstacleWithoutRefundOfLaterPlanning() {
        Set<String> farm=new HashSet<>(); for(int x=0;x<300;x++) farm.add(x+",0,0"); for(int x=0;x<300;x++) farm.add(x+",1,0");
        FarmingRowToolsModel.SowWorld flat=new FarmingRowToolsModel.SowWorld(){
            public String substrate(int x,int y,int z){ return farm.contains(x+","+y+","+z)?"minecraft:farmland[moisture=7]":null; }
            public boolean empty(int x,int y,int z){ return true; }
            public String cropBlockId(){ return "minecraft:wheat[age=0]"; }
        };
        var full=FarmingRowToolsModel.sowRow(0,0,0,BuilderRulerModel.Facing.EAST,400,300,"minecraft:wheat_seeds","minecraft:wheat[age=0]",flat);
        assertTrue(full.accepted()); assertEquals(250,full.sowings().size()); assertEquals(250,full.seedsUsed()); assertEquals(50,full.remainingSeeds()); assertEquals("capped_at_250_crops",full.reason());
        FarmingRowToolsModel.SowWorld blocked=new FarmingRowToolsModel.SowWorld(){
            public String substrate(int x,int y,int z){ return farm.contains(x+","+y+","+z)?"minecraft:farmland[moisture=7]":null; }
            public boolean empty(int x,int y,int z){ return x!=3||y!=0; }
            public String cropBlockId(){ return "minecraft:wheat[age=0]"; }
        };
        var stop=FarmingRowToolsModel.sowRow(0,0,0,BuilderRulerModel.Facing.EAST,10,10,"minecraft:wheat_seeds","minecraft:wheat[age=0]",blocked);
        assertEquals(3,stop.sowings().size()); assertEquals(3,stop.seedsUsed()); assertEquals(7,stop.remainingSeeds()); assertEquals("row_stopped_at_obstacle_no_refund",stop.reason());
        var wrong=FarmingRowToolsModel.sowRow(0,2,0,BuilderRulerModel.Facing.EAST,10,10,"minecraft:wheat_seeds","minecraft:wheat[age=0]",flat); assertFalse(wrong.accepted()); assertEquals("clicked_block_not_farmland",wrong.reason());
    }
}
