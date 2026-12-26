package io.github.bogdanvelicu.kelpie.agent.build;

/**
 * Pure harvest-cycle model using the documented Replenish enchant: breaking a mature Wheat/Carrot/Potato/Nether Wart/
 * Cocoa crop automatically replants it at age0 using one replacement item from inventory. No separate right-click
 * sowing step belongs in the harvest loop. Dropped produce and farming fortune/enchant multipliers are outside scope.
 */
public final class ReplenishHarvestModel {
    public enum Crop { WHEAT(7,"minecraft:wheat_seeds"), CARROTS(7,"minecraft:carrot"), POTATOES(7,"minecraft:potato"), NETHER_WART(3,"minecraft:nether_wart"), COCOA(2,"minecraft:cocoa_beans");
        public final int matureAge; public final String replaceItem; Crop(int a,String i){matureAge=a;replaceItem=i;} }
    public record Result(boolean brokeCrop, boolean mature, boolean replanted, int newAge, int replacementsUsed, int inventoryAfter, String reason) { }
    private ReplenishHarvestModel(){ }
    public static Result harvest(Crop crop,int currentAge,int inventoryReplacements, boolean hasReplenish) {
        if(crop==null||currentAge<0||inventoryReplacements<0) return new Result(false,false,false,currentAge,0,Math.max(0,inventoryReplacements),"invalid_request");
        if(!hasReplenish) return new Result(true,currentAge>=crop.matureAge,false,0,0,inventoryReplacements,"no_replenish_tool_manual_replant_needed");
        if(currentAge<crop.matureAge) return new Result(false,false,false,currentAge,0,inventoryReplacements,"immature_crop_not_broken");
        if(inventoryReplacements<1) return new Result(true,true,false,0,0,0,"mature_harvested_no_replacement_item_left_soil_empty");
        return new Result(true,true,true,0,1,inventoryReplacements-1,"replenish_auto_replanted_age0");
    }
}
