package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure model for Nether Wart Pouch / Nether Wart Basket based on wiki facts: RARE storage tool, left-click storage
 * holds 54 stacks (3456 items); right-click Alchemist's Bliss plants up to 250 Nether Warts on a row of Soul Sand,
 * consuming stored items; an obstacle later in the row does not refund non-sown crops. Direction and start-cell
 * details are explicit assumptions: horizontal cardinal row from clicked Soul Sand, consecutive empty cells, up to
 * requested length/supply. No live SkyBlock validation is claimed.
 */
public final class NetherWartPouchModel {
    public static final int STORAGE_CAPACITY = 54 * 64, MAX_PER_USE = 250;
    public static final String WART = "minecraft:nether_wart", WART_BLOCK = "minecraft:nether_wart[age=0]", SOUL_SAND = "minecraft:soul_sand";
    public record Cell(int x,int y,int z) { }
    public record Result(boolean accepted,List<Cell> planted,int plantedCount,int remainingStored,int requested,int capped,String reason) {
        public Result { planted = List.copyOf(planted); }
    }
    public interface World { String blockAt(int x,int y,int z); boolean empty(int x,int y,int z); }
    private NetherWartPouchModel(){ }
    public static Result sow(int originX,int originY,int originZ,BuilderRulerModel.Facing facing,int requestedLength,int storedWart,World world){
        if(facing==null||world==null||requestedLength<1||storedWart<0||storedWart>STORAGE_CAPACITY)
            return new Result(false,List.of(),0,Math.max(0,storedWart),requestedLength,0,"invalid_pouch_request");
        int cap=Math.min(MAX_PER_USE,requestedLength), budget=Math.min(cap,storedWart); List<Cell> out=new ArrayList<>(); String reason="alchemists_bliss_row";
        for(int i=0;i<cap;i++){
            int x=originX+facing.dx*i,y=originY,z=originZ+facing.dz*i;
            if(!SOUL_SAND.equals(world.blockAt(x,y,z))){reason=i==0?"clicked_block_not_soul_sand":"row_stopped_at_non_soul_sand";break;}
            if(!world.empty(x,y,z)){reason="row_stopped_at_obstacle_no_refund";break;}
            if(out.size()>=budget){reason="pouch_storage_limited";break;}
            out.add(new Cell(x,y,z));
        }
        if(out.isEmpty()) return new Result(false,List.of(),0,storedWart,requestedLength,cap,reason);
        if(reason.equals("alchemists_bliss_row")&&requestedLength>MAX_PER_USE) reason="capped_at_250_crops";
        int used=out.size(); return new Result(true,List.copyOf(out),used,storedWart-used,requestedLength,cap,reason);
    }
    /** Left-click storage transfer is capped by remaining pouch capacity; returns accepted amount. */
    public static int store(int storedWart,int transferringItems){
        if(storedWart<0||storedWart>STORAGE_CAPACITY||transferringItems<0) return 0;
        return Math.min(transferringItems,STORAGE_CAPACITY-storedWart);
    }
}
