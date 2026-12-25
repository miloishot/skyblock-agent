package io.github.bogdanvelicu.kelpie.agent.movement;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BridgePlannerTest {
    private static final BridgePlanner.Policy P = BridgePlanner.Policy.defaultSafe();
    private static final BridgePlanner.Cell GROUND = new BridgePlanner.Cell(99, true, true, true, false);
    private static final BridgePlanner.Cell VOID = new BridgePlanner.Cell(-1, false, true, true, false);

    private static BridgePlanner.Terrain line(int length, Map<Integer, BridgePlanner.Cell> overrides) {
        Map<Integer, BridgePlanner.Cell> cells = new HashMap<>();
        for (int i = 1; i < length; i++) cells.put(i, VOID);
        cells.put(length, GROUND);
        cells.putAll(overrides);
        return (x, z) -> { int i = z - 7; return x == 7 ? cells.get(i) : null; };
    }

    @Test
    void straightPrivateGapWithinLimitWithEnoughBlocksPlansBridge() {
        BridgePlanner.Plan p = BridgePlanner.plan(7, 100, 7, 0, 1, 16, line(16, Map.of()), 16, true, P);
        assertTrue(p.allowed());
        assertEquals(15, p.gapBlocks());
        assertEquals(15, p.blocksRequired());
        assertEquals("straight_private_bridge_plan", p.reason());
    }

    @Test
    void insufficientBlocksPublicContextLongGapAndWrongDirectionFailClosed() {
        assertEquals("insufficient_placeable_blocks", BridgePlanner.plan(7,100,7,0,1,16,line(16,Map.of()),15,true,P).reason());
        assertEquals("bridge_context_not_private_or_garden", BridgePlanner.plan(7,100,7,0,1,16,line(16,Map.of()),99,false,P).reason());
        assertEquals("gap_exceeds_bridge_limit", BridgePlanner.plan(7,100,7,0,1,26,line(26,Map.of()),99,true,new BridgePlanner.Policy(24,0,256,1,true)).reason());
        assertEquals("bridge_must_be_cardinal_straight", BridgePlanner.plan(7,100,7,1,1,16,line(16,Map.of()),99,true,P).reason());
        assertEquals("missing_terrain_or_policy", BridgePlanner.plan(7,100,7,0,1,16,null,99,true,P).reason());
    }

    @Test
    void hazardsFluidsMissingClearanceOffLevelTargetAndUnknownCellsStop() {
        assertEquals("hazard_over_gap", BridgePlanner.plan(7,100,7,0,1,5,line(5,Map.of(2,new BridgePlanner.Cell(-1,false,true,true,true))),99,true,P).reason());
        assertEquals("gap_not_clear", BridgePlanner.plan(7,100,7,0,1,5,line(5,Map.of(2,new BridgePlanner.Cell(-1,false,false,true,false))),99,true,P).reason());
        assertEquals("target_not_same_level_support", BridgePlanner.plan(7,100,7,0,1,5,line(5,Map.of(5,new BridgePlanner.Cell(100,true,true,true,false))),99,true,P).reason());
        assertEquals("unknown_terrain", BridgePlanner.plan(7,100,7,0,1,5,(x,z)->null,99,true,P).reason());
        assertEquals("non_uniform_gap_terrain", BridgePlanner.plan(7,100,7,0,1,5,line(5,Map.of(2,new BridgePlanner.Cell(100,true,true,true,false))),99,true,P).reason());
        assertEquals("unsafe_build_level", BridgePlanner.plan(7,-1,7,0,1,5,line(5,Map.of()),99,true,P).reason());
    }

    @Test
    void walkableGroundNeedsNoBridgeAndZeroBlocksAreNotMistakenForSuccess() {
        assertEquals(BridgePlanner.Status.NO_BRIDGE, BridgePlanner.plan(7,100,7,0,1,3,line(3,Map.of(1,GROUND)),0,true,P).status());
        assertEquals("insufficient_placeable_blocks", BridgePlanner.plan(7,100,7,0,1,2,line(2,Map.of()),0,true,P).reason());
        assertEquals("insufficient_placeable_blocks", BridgePlanner.plan(7,100,7,0,1,2,line(2,Map.of()),-1,true,P).reason());
    }
}
