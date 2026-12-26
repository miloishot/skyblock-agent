package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure row-tool test model from Hypixel wiki facts. Hoe of Greatest Tilling: EPIC hoe, right-click tills a whole row;
 * Dirt, Grass, Coarse Dirt, Podzol are applicable. Basket of Seeds: EPIC Farmer's Delight right-click seeds a row of
 * farmland, consumes crops, maximum 250 crops per use on Grass/Farmland/Sand/Jungle Log; later obstacle does not
 * refund unused crops. Undocumented direction/range details are explicit assumptions: row starts at clicked block and
 * runs horizontally in the player's cardinal facing; tilling stops at the first non-applicable cell; sowing fills
 * consecutive eligible empty cells up to requested length<=250 and available crop items, stopping at obstacle.
 */
public final class FarmingRowToolsModel {
    public static final int BASKET_MAX_CROPS = 250;
    public record TillResult(List<Target> targets, String reason) { }
    public record Target(int x,int y,int z,String blockId) { }
    public record SowResult(boolean accepted,List<Target> sowings,int seedsUsed,int remainingSeeds,String reason) {
        public SowResult { sowings=List.copyOf(sowings); }
    }
    public interface TillWorld { boolean tillable(int x,int y,int z); String blockAfterTill(int x,int y,int z); }
    public interface SowWorld { String substrate(int x,int y,int z); boolean empty(int x,int y,int z); String cropBlockId(); }
    private FarmingRowToolsModel() { }
    public static TillResult tillRow(int originX,int originY,int originZ, BuilderRulerModel.Facing facing,int maxLength,TillWorld world) {
        if(facing==null||world==null||maxLength<1) return new TillResult(List.of(),"invalid_till_request");
        List<Target> out=new ArrayList<>(); boolean obstacle=false;
        for(int i=0;i<maxLength;i++){
            int x=originX+facing.dx*i,y=originY,z=originZ+facing.dz*i;
            if(!world.tillable(x,y,z)){ obstacle=i>0; break; }
            String after=world.blockAfterTill(x,y,z); if(after==null||after.isBlank()) return new TillResult(List.of(),"unknown_tilled_state"); out.add(new Target(x,y,z,after));
        }
        return new TillResult(List.copyOf(out),out.isEmpty()?"clicked_block_not_tillable":obstacle?"till_row_stopped_at_obstacle":"tilled_full_row");
    }
    /** Basket of Seeds assumes a single crop type item; Grass/Sand/Jungle Log path is outside this wheat-like model. */
    public static SowResult sowRow(int originX,int originY,int originZ, BuilderRulerModel.Facing facing,int requestedLength,
                                   int availableSeeds, String cropItemId, String cropBlockId, SowWorld world) {
        if(facing==null||world==null||cropItemId==null||cropItemId.isBlank()||cropBlockId==null||cropBlockId.isBlank()||availableSeeds<0||requestedLength<1)
            return new SowResult(false,List.of(),0,availableSeeds,"invalid_sow_request");
        int cap=Math.min(BASKET_MAX_CROPS,requestedLength); int budget=Math.min(cap,availableSeeds); List<Target> out=new ArrayList<>(); String reason="sowed_row";
        for(int i=0;i<cap;i++){
            int x=originX+facing.dx*i,y=originY,z=originZ+facing.dz*i;
            String sub=world.substrate(x,y,z);
            if(sub==null||!sub.startsWith("minecraft:farmland")){ reason=i==0?"clicked_block_not_farmland":"row_stopped_at_non_farmland"; break; }
            // The crop is planted in the air cell directly above the farmland substrate.
            if(!world.empty(x,y+1,z)){ reason="row_stopped_at_obstacle_no_refund"; break; }
            if(out.size()>=budget){ reason="seed_supply_limited"; break; }
            out.add(new Target(x,y+1,z,cropBlockId));
        }
        if(out.isEmpty()) return new SowResult(false,List.of(),0,availableSeeds,reason);
        if(reason.equals("sowed_row") && requestedLength>BASKET_MAX_CROPS) reason="capped_at_250_crops";
        // Documented quirk: an obstacle later in the row does not refund seeds/crops already committed for this use.
        int consumed=out.size();
        return new SowResult(true,List.copyOf(out),consumed,availableSeeds-consumed,reason);
    }
}
