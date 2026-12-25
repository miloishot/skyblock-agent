package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BuildPlannerTest {
    private static BuildPlanner.Target t(int x,int y,int z,String id,int layer){return new BuildPlanner.Target(x,y,z,id,layer);}
    @Test
    void ordersByLayerThenBottomUpAndBuildsBlockDemand() {
        List<BuildPlanner.Target> input = List.of(t(1,101,1,"minecraft:stone",1),t(2,100,1,"minecraft:dirt",0),t(1,100,1,"minecraft:stone",0),t(1,100,2,"minecraft:stone",1));
        BuildPlanner.Plan p = BuildPlanner.plan(input, 100);
        assertTrue(p.accepted());
        assertEquals(List.of(t(1,100,1,"minecraft:stone",0),t(2,100,1,"minecraft:dirt",0),t(1,100,2,"minecraft:stone",1),t(1,101,1,"minecraft:stone",1)),p.orderedTargets());
        assertEquals(3,p.requiredByBlock().get("minecraft:stone"));
        assertEquals(1,p.requiredByBlock().get("minecraft:dirt"));
        assertEquals(Map.of("minecraft:stone",1,"minecraft:dirt",1),BuildPlanner.missing(p,Map.of("minecraft:stone",2,"minecraft:dirt",0)));
        assertTrue(BuildPlanner.missing(p,Map.of("minecraft:stone",3,"minecraft:dirt",1)).isEmpty());
    }
    @Test
    void duplicatePositionsUnknownBlocksEmptyOversizeAndInvalidLimitsFailClosed() {
        assertEquals("duplicate_target_position:1,100,1",BuildPlanner.plan(List.of(t(1,100,1,"minecraft:stone",0),t(1,100,1,"minecraft:dirt",1)),10).reason());
        assertFalse(BuildPlanner.plan(List.of(),10).accepted());
        assertFalse(BuildPlanner.plan(List.of(t(1,100,1,"minecraft:stone",0)),0).accepted());
        assertFalse(BuildPlanner.plan(List.of(t(1,100,1,"minecraft:stone",0),t(2,100,1,"minecraft:stone",0)),1).accepted());
        assertFalse(new BuildPlanner.Plan(false,List.of(),Map.of(),"bad").accepted());
        assertThrows(IllegalArgumentException.class,()->t(1,100,1," ",0));
        assertThrows(IllegalArgumentException.class,()->t(1,100,1,"minecraft:stone",-1));
        assertTrue(BuildPlanner.missing(null,null).isEmpty());
    }
}
