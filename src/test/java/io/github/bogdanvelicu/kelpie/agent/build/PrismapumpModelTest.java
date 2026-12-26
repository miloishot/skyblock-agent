package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PrismapumpModelTest {
    private static final class W implements PrismapumpModel.World {
        Set<String> air=new HashSet<>(), support=new HashSet<>();
        void channel(int x,int y,int z){air.add(k(x,y,z));support.add(k(x,y,z));}
        void obstacle(int x,int y,int z){air.remove(k(x,y,z));}
        void unsupported(int x,int y,int z){air.add(k(x,y,z));support.remove(k(x,y,z));}
        public boolean air(int x,int y,int z){return air.contains(k(x,y,z));}
        public boolean solidSupportBelow(int x,int y,int z){return support.contains(k(x,y,z));}
        static String k(int x,int y,int z){return x+","+y+","+z;}
    }
    @Test void pumpsContainedWaterLineUntilObstacleOrUnsupportedGap(){
        W w=new W(); w.channel(0,0,0); for(int x=1;x<=5;x++) w.channel(x,0,0); w.unsupported(6,0,0);
        var p=PrismapumpModel.plan(0,0,0,BuilderRulerModel.Facing.EAST,10,w);
        assertTrue(p.accepted()); assertEquals(5,p.waterCells().size()); assertEquals(1,p.waterCells().get(0).x()); assertEquals(5,p.waterCells().get(4).x()); assertEquals("pump_stopped_at_unsupported_gap",p.reason());
        W b=new W(); b.channel(0,0,0); b.channel(1,0,0); b.channel(2,0,0); b.obstacle(3,0,0); b.channel(4,0,0);
        var stopped=PrismapumpModel.plan(0,0,0,BuilderRulerModel.Facing.EAST,10,b); assertEquals(2,stopped.waterCells().size()); assertEquals("pump_stopped_at_obstacle",stopped.reason());
        b.unsupported(-1,0,0);
        var first=PrismapumpModel.plan(0,0,0,BuilderRulerModel.Facing.WEST,10,b); assertFalse(first.accepted()); assertEquals("pump_first_cell_unsupported",first.reason());
    }
    @Test void capsAt159AndRequiresSolidClick(){
        W w=new W(); w.channel(0,0,0); for(int x=1;x<=200;x++) w.channel(x,0,0);
        var p=PrismapumpModel.plan(0,0,0,BuilderRulerModel.Facing.EAST,500,w); assertTrue(p.accepted()); assertEquals(159,p.waterCells().size()); assertEquals(159,p.capped()); assertEquals("pumped_water_capped_at_159",p.reason());
        W clay=new W(); clay.channel(1,1,0); var bad=PrismapumpModel.plan(0,0,0,BuilderRulerModel.Facing.EAST,5,clay); assertFalse(bad.accepted()); assertEquals("invalid_pump_request_or_non_solid_click",bad.reason());
    }
}
