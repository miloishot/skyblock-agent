package io.github.bogdanvelicu.kelpie.agent.build;

/**
 * Pure test model of InfiniDirt Wand based on Hypixel wiki: UNCOMMON, right-click places Dirt for 1 coin per block;
 * no Dirt item is required; can supply dirt inside Builder's Wand/Ruler and still costs 1 coin per block. It only
 * places against ordinary full solid supports, not farmland/water/glowstone/crops. These are model semantics, not a
 * claim of live SkyBlock validation. No wand cooldown is modelled (community sources disagree/150ms is unofficial).
 */
public final class InfiniDirtWandModel {
    public static final String DIRT = "minecraft:dirt";
    public enum Normal { UP(0,1,0), DOWN(0,-1,0), NORTH(0,0,-1), SOUTH(0,0,1), EAST(1,0,0), WEST(-1,0,0);
        final int dx,dy,dz; Normal(int dx,int dy,int dz){this.dx=dx;this.dy=dy;this.dz=dz;} }
    public record Direct(boolean placed, int targetX,int targetY,int targetZ,int coinsSpent,int purseAfter,String reason) { }
    public record Budget(boolean usable, int acceptedFills, int coinsSpent, int purseAfter, String reason) { }
    public interface World { boolean air(int x,int y,int z); boolean ordinaryFullSolidSupport(int x,int y,int z); }
    private InfiniDirtWandModel() { }
    /** Right-click ability: one dirt block in the air cell adjacent to the clicked solid face; cost exactly one coin. */
    public static Direct place(int supportX,int supportY,int supportZ, Normal normal, int purse, World world) {
        if(normal==null||world==null||purse<0) return new Direct(false,supportX,supportY,supportZ,0,purse,"invalid_request");
        if(purse<1) return new Direct(false,supportX,supportY,supportZ,0,purse,"insufficient_coins");
        if(!world.ordinaryFullSolidSupport(supportX,supportY,supportZ)) return new Direct(false,supportX,supportY,supportZ,0,purse,"unsupported_support_block");
        int x=supportX+normal.dx,y=supportY+normal.dy,z=supportZ+normal.dz;
        if(!world.air(x,y,z)) return new Direct(false,x,y,z,0,purse,"target_not_replaceable_air");
        return new Direct(true,x,y,z,1,purse-1,"infini_dirt_placed");
    }
    /** Supply estimate for a planned wand/ruler line: only Dirt may be funded, each accepted fill costs one coin. */
    public static Budget fundLine(String blockId,int desiredFills,int purse,int ordinaryInventoryDirt,int wandStorageDirt) {
        if(blockId==null||desiredFills<1||purse<0||ordinaryInventoryDirt<0||wandStorageDirt<0) return new Budget(false,0,0,Math.max(0,purse),"invalid_request");
        if(!DIRT.equals(blockId)) return new Budget(false,0,0,purse,"infini_dirt_only_funds_dirt");
        int ordinary=ordinaryInventoryDirt+wandStorageDirt;
        // History note: old bug (fixed Apr 2021) consumed both dirt items and coins. Model assumes the fixed behavior:
        // ordinary Dirt supply is used first, only the remainder is funded by coins, one coin per block.
        int remainder=Math.max(0,desiredFills-ordinary);
        int funded=Math.min(remainder,purse);
        int accepted=ordinary+funded;
        if(accepted==0) return new Budget(false,0,0,purse,"no_dirt_and_no_coins");
        return new Budget(true,accepted,funded,purse-funded,funded<remainder?"coin_limited":"infinite_dirt_supplied");
    }
}
