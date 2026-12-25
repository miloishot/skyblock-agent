package io.github.bogdanvelicu.kelpie.agent.movement;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class BridgeInventoryPolicyTest {
    private static BridgeInventoryPolicy.Slot s(int n, String id, int count, boolean solid, boolean placeable, boolean gravity, boolean hazard) {
        return new BridgeInventoryPolicy.Slot(n,id,count,solid,placeable,gravity,hazard);
    }
    @Test
    void onlyKnownSafeFullCubeHotbarBlocksCountTowardGapPlusReserve() {
        List<BridgeInventoryPolicy.Slot> inv = List.of(
                s(0,"minecraft:stone",16,true,true,false,false),
                s(1,"minecraft:oak_planks",8,true,true,false,false),
                s(2,"minecraft:sand",64,true,true,true,false),
                s(3,"minecraft:water_bucket",1,true,true,false,true),
                s(4,"minecraft:oak_slab",64,false,true,false,false),
                s(5,"minecraft:diamond_sword",1,false,false,false,false));
        BridgeInventoryPolicy.Selection ok = BridgeInventoryPolicy.select(inv, 20, 1);
        assertTrue(ok.enough());
        assertEquals(24, ok.usableCount());
        assertEquals(2, ok.sourceSlots().size());
        assertFalse(ok.sourceSlots().stream().anyMatch(x -> x.gravityBlock() || x.hazardOrFluid() || !x.fullCubeSolid()));
    }
    @Test
    void unknownUnsafeOrInsufficientHotbarNeverPlansBridgeBlocks() {
        assertFalse(BridgeInventoryPolicy.select(List.of(s(0,"minecraft:gravel",64,true,true,true,false)), 1, 1).enough());
        assertFalse(BridgeInventoryPolicy.select(List.of(s(0,"mystery:block",64,true,true,false,false)), 1, 0).enough());
        assertFalse(BridgeInventoryPolicy.select(List.of(s(0,"minecraft:stone",15,true,true,false,false)), 15, 1).enough());
        assertFalse(BridgeInventoryPolicy.select(null, 1, 0).enough());
        assertEquals("safe_hotbar_blocks_available", BridgeInventoryPolicy.select(List.of(s(0,"minecraft:cobblestone",15,true,true,false,false)), 15, 0).reason());
        assertThrows(IllegalArgumentException.class, () -> s(9,"minecraft:stone",1,true,true,false,false));
    }
}
