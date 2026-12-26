package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReplenishHarvestModelTest {
    @Test void harvestCycleBreaksMatureCropAndAutoReplantsFromInventory() {
        var wheat=ReplenishHarvestModel.harvest(ReplenishHarvestModel.Crop.WHEAT,7,10,true);
        assertTrue(wheat.brokeCrop()); assertTrue(wheat.mature()); assertTrue(wheat.replanted()); assertEquals(0,wheat.newAge()); assertEquals(1,wheat.replacementsUsed()); assertEquals(9,wheat.inventoryAfter()); assertEquals("replenish_auto_replanted_age0",wheat.reason());
        var immature=ReplenishHarvestModel.harvest(ReplenishHarvestModel.Crop.WHEAT,6,10,true); assertFalse(immature.brokeCrop()); assertEquals("immature_crop_not_broken",immature.reason());
        var empty=ReplenishHarvestModel.harvest(ReplenishHarvestModel.Crop.NETHER_WART,3,0,true); assertTrue(empty.brokeCrop()); assertFalse(empty.replanted()); assertEquals("mature_harvested_no_replacement_item_left_soil_empty",empty.reason());
        var noEnchant=ReplenishHarvestModel.harvest(ReplenishHarvestModel.Crop.COCOA,2,10,false); assertTrue(noEnchant.brokeCrop()); assertFalse(noEnchant.replanted()); assertEquals("no_replenish_tool_manual_replant_needed",noEnchant.reason());
        // Explicit full sweep of the real wheat plot: 10834 mature wheat, exactly 10834 replacement seeds.
        int inventory=10834, replanted=0; for(int i=0;i<10834;i++){var r=ReplenishHarvestModel.harvest(ReplenishHarvestModel.Crop.WHEAT,7,inventory,true); if(r.replanted()){inventory=r.inventoryAfter();replanted++;}} assertEquals(10834,replanted); assertEquals(0,inventory);
    }
}
