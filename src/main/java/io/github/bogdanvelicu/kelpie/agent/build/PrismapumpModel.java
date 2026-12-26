package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure Prismapump test model. Wiki facts: used on a solid block it pumps water in the player's facing direction until
 * an obstruction or 159 blocks; requires a supporting block under the water source; since 0.18 it activates directly
 * from the item and remains in inventory. Opposite direction only behaves like a normal bucket flow and is not modelled.
 * Assumption: first pumped source is the cell adjacent to the clicked solid block in the cardinal facing direction,
 * each source needs air/replaceable space and a solid support directly below; line stops at an obstruction or gap.
 */
public final class PrismapumpModel {
    public static final int MAX_PUMPED_WATER = 159;
    public record Cell(int x,int y,int z) { }
    public record Result(boolean accepted,List<Cell> waterCells,int requested,int capped,String reason) {
        public Result { waterCells=List.copyOf(waterCells); }
    }
    public interface World { boolean air(int x,int y,int z); boolean solidSupportBelow(int x,int y,int z); }
    private PrismapumpModel(){ }
    public static Result plan(int solidX,int solidY,int solidZ,BuilderRulerModel.Facing facing,int requestedLength,World world){
        if(facing==null||world==null||requestedLength<1||!world.solidSupportBelow(solidX,solidY,solidZ))
            return new Result(false,List.of(),requestedLength,0,"invalid_pump_request_or_non_solid_click");
        int cap=Math.min(MAX_PUMPED_WATER,requestedLength); List<Cell> out=new ArrayList<>(); String reason="pumped_water_line";
        for(int i=1;i<=cap;i++){
            int x=solidX+facing.dx*i,y=solidY,z=solidZ+facing.dz*i;
            if(!world.air(x,y,z)){reason=i==1?"pump_start_blocked":"pump_stopped_at_obstacle";break;}
            if(!world.solidSupportBelow(x,y,z)){reason=i==1?"pump_first_cell_unsupported":"pump_stopped_at_unsupported_gap";break;}
            out.add(new Cell(x,y,z));
        }
        if(out.isEmpty()) return new Result(false,List.of(),requestedLength,cap,reason);
        if(out.size()==cap&&requestedLength>MAX_PUMPED_WATER) reason="pumped_water_capped_at_159";
        return new Result(true,out,requestedLength,cap,reason);
    }
}
