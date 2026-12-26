package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class NetherWartPouchModelTest {
    private static final class W implements NetherWartPouchModel.World {
        final Map<String,String> blocks=new HashMap<>(); final Set<String> occupied=new HashSet<>();
        void soul(int x,int z){blocks.put(x+",0,"+z,NetherWartPouchModel.SOUL_SAND);}
        public String blockAt(int x,int y,int z){return blocks.get(x+","+y+","+z);}
        public boolean empty(int x,int y,int z){return !occupied.contains(x+","+y+","+z);}
    }
    @Test void plantsSoulSandRowUpToStorageThen250Cap(){
        W w=new W(); for(int x=0;x<300;x++) w.soul(x,0);
        var r=NetherWartPouchModel.sow(0,0,0,BuilderRulerModel.Facing.EAST,400,300,w);
        assertTrue(r.accepted()); assertEquals(250,r.plantedCount()); assertEquals(50,r.remainingStored()); assertEquals("capped_at_250_crops",r.reason());
        var low=NetherWartPouchModel.sow(0,0,0,BuilderRulerModel.Facing.EAST,10,4,w); assertEquals(4,low.plantedCount()); assertEquals(0,low.remainingStored()); assertEquals("pouch_storage_limited",low.reason());
        assertEquals(3456,NetherWartPouchModel.STORAGE_CAPACITY); assertEquals(56,NetherWartPouchModel.store(3400,100)); assertEquals(0,NetherWartPouchModel.store(3456,1));
    }
    @Test void stopsAtNonSoulSandOrObstacleAndRejectsWrongClick(){
        W w=new W(); for(int x=0;x<6;x++) w.soul(x,0); w.occupied.add("2,0,0");
        var r=NetherWartPouchModel.sow(0,0,0,BuilderRulerModel.Facing.EAST,10,20,w);
        assertTrue(r.accepted()); assertEquals(2,r.plantedCount()); assertEquals(18,r.remainingStored()); assertEquals("row_stopped_at_obstacle_no_refund",r.reason());
        W g=new W(); for(int x=0;x<3;x++) g.soul(x,0); g.blocks.put("1,0,0","minecraft:dirt");
        var wrong=NetherWartPouchModel.sow(1,0,0,BuilderRulerModel.Facing.EAST,3,5,g); assertFalse(wrong.accepted()); assertEquals("clicked_block_not_soul_sand",wrong.reason());
        var cut=NetherWartPouchModel.sow(0,0,0,BuilderRulerModel.Facing.EAST,10,5,g); assertTrue(cut.accepted()); assertEquals(1,cut.plantedCount()); assertEquals("row_stopped_at_non_soul_sand",cut.reason());
    }
}
