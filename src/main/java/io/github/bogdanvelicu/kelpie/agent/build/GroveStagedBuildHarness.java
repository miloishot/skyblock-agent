package io.github.bogdanvelicu.kelpie.agent.build;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;

/**
 * Staged server-side execution harness for the extracted GroveManDan blueprint. This first harness is a BULK FIXTURE
 * executor: it applies the exact resolved state per cell stage-by-stage and reports after each stage. It deliberately
 * does NOT claim player/tool interaction, reach or no-teleport compliance; the tool-driven walk/flight harness is a
 * separate layer still to be implemented on top of these verified stage boundaries.
 */
public final class GroveStagedBuildHarness {
    public record StageResult(int stage,int blueprintY,int cells,int nonAirApplied,String verification){ }
    public record Result(int stages,int cells,int nonAirApplied,List<StageResult> stageResults,GroveBlueprintDiff.Report finalDiff){ }
    public record FoundationResult(int layers,int rows,int blocks,int coinsUsed,int virtualPurseAfter,boolean exactFoundation){ }
    private GroveStagedBuildHarness(){ }
    public static Result executeBulkFixture(ServerLevel level,SchematicLoader.Schematic blueprint,int originX,int originY,int originZ) {
        List<GroveBuildPlan.Stage> plan=GroveBuildPlan.fromSchematic(blueprint,originX,originY,originZ);
        List<StageResult> out=new ArrayList<>(); int total=0,nonAir=0; Map<String,BlockState> cache=new HashMap<>();
        for(var stage:plan){
            int applied=0;
            for(var cell:stage.cells()){
                BlockState state=cache.computeIfAbsent(cell.state().canonical(),k->MinecraftBlockStateResolver.resolve(cell.state()));
                level.setBlock(new BlockPos(cell.x(),cell.y(),cell.z()),state,2); // flags2: update clients, no neighbour physics replay
                if(!state.isAir()){applied++;nonAir++;} total++;
            }
            out.add(new StageResult(stage.stage(),stage.blueprintY(),stage.cells().size(),applied,"stage_applied_bulk_fixture"));
        }
        var diff=MinecraftGroveSnapshot.verify(level,originX,originY,originZ,blueprint);
        return new Result(plan.size(),total,nonAir,List.copyOf(out),diff);
    }
    /**
     * ORIGINAL-RULER-MODEL TOOL PREFIX (bulk server application, not live clicks/walking): reconstruct Y0-2 Dirt using
     * BuilderRulerModel.planPlacementWithInfiniDirt for each row. A temporary scaffold Dirt at x=originX-1 seeds each
     * row because our documented Ruler assumption starts a line one cell forward of its support; scaffold sits outside
     * the verified footprint. No ordinary Dirt inventory/storage: every footprint Dirt is funded by stored InfiniDirt at
     * one coin each. This is only the Dirt foundation prefix; remaining stages are not built by this method.
     */
    public static FoundationResult executeRulerDirtFoundationPrefix(ServerLevel level,SchematicLoader.Schematic blueprint,int originX,int originY,int originZ,int virtualPurse){
        if(blueprint.width()!=94||blueprint.height()<3||blueprint.length()!=93)throw new IllegalArgumentException("expected94x10x93 Grove blueprint");
        int purse=virtualPurse,used=0,rows=0,blocks=0;
        BuilderRulerModel.World world=new BuilderRulerModel.World(){
            public boolean replaceable(int x,int y,int z){return level.getBlockState(new BlockPos(x,y,z)).isAir();}
            public boolean blockAt(int x,int y,int z,String id){return BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(x,y,z)).getBlock()).toString().equals(id);}
        };
        for(int layer=0;layer<3;layer++){
            int y=originY+layer;
            for(int z=originZ;z<originZ+93;z++){
                // Scaffold outside footprint, not supplied by blueprint and excluded from final footprint comparison.
                BlockPos seed=new BlockPos(originX-1,y,z); level.setBlock(seed,net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(),2);
                var funded=BuilderRulerModel.planPlacementWithInfiniDirt("minecraft:dirt",originX-1,y,z,BuilderRulerModel.ClickFace.TOP,BuilderRulerModel.Facing.EAST,94,0,0,true,purse,world);
                if(!funded.placement().placed()||funded.placement().fills().size()!=94)throw new IllegalStateException("Ruler row rejected layer="+layer+" z="+z+" reason="+funded.placement().reason());
                for(var t:funded.placement().fills())level.setBlock(new BlockPos(t.x(),t.y(),t.z()),net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(),2);
                used+=funded.coinsUsed();purse=funded.purseAfter();blocks+=funded.placement().fills().size();rows++;
                if(!funded.infiniDirtSupplied()||funded.placement().inventoryUsed()!=0||funded.placement().storageUsed()!=0)throw new IllegalStateException("expected InfiniDirt-only funding "+funded);
            }
        }
        boolean exact=true;
        for(int layer=0;layer<3;layer++)for(int z=0;z<93;z++)for(int x=0;x<94;x++){
            var st=level.getBlockState(new BlockPos(originX+x,originY+layer,originZ+z));
            if(!st.is(net.minecraft.world.level.block.Blocks.DIRT))exact=false;
        }
        return new FoundationResult(3,rows,blocks,used,purse,exact);
    }
    /**
     * Next builder phase using the same ORIGINAL Ruler/InfiniDirt model: lay a complete temporary Dirt slab at the
     * next Y layer (93 rows x94). For the real Grove blueprint Y3 this deliberately overlays1916 cells whose final
     * material is Soul Sand/Farmland/flowing Water; those must be replaced by later tool phases. It is an intermediate
     * construction state, not a final matching layer. Bulk model application; no live clicks/walking.
     */
    public static FoundationResult executeRulerFullDirtSlab(ServerLevel level,int originX,int y,int originZ,int virtualPurse){
        int purse=virtualPurse,used=0,blocks=0,rows=0;BuilderRulerModel.World world=new BuilderRulerModel.World(){
            public boolean replaceable(int x,int yy,int z){return level.getBlockState(new BlockPos(x,yy,z)).isAir();}
            public boolean blockAt(int x,int yy,int z,String id){return BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(x,yy,z)).getBlock()).toString().equals(id);}
        };
        for(int z=originZ;z<originZ+93;z++){
            BlockPos seed=new BlockPos(originX-1,y,z);level.setBlock(seed,net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(),2);
            var funded=BuilderRulerModel.planPlacementWithInfiniDirt("minecraft:dirt",originX-1,y,z,BuilderRulerModel.ClickFace.TOP,BuilderRulerModel.Facing.EAST,94,0,0,true,purse,world);
            if(!funded.placement().placed()||funded.placement().fills().size()!=94)throw new IllegalStateException("Ruler slab row rejected z="+z+" reason="+funded.placement().reason());
            for(var t:funded.placement().fills())level.setBlock(new BlockPos(t.x(),t.y(),t.z()),net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(),2);
            used+=funded.coinsUsed();purse=funded.purseAfter();blocks+=funded.placement().fills().size();rows++;
            if(!funded.infiniDirtSupplied()||funded.placement().inventoryUsed()!=0||funded.placement().storageUsed()!=0)throw new IllegalStateException("expected InfiniDirt-only slab funding "+funded);
        }
        boolean full=true;for(int z=0;z<93;z++)for(int x=0;x<94;x++)if(!level.getBlockState(new BlockPos(originX+x,y,originZ+z)).is(net.minecraft.world.level.block.Blocks.DIRT))full=false;
        return new FoundationResult(1,rows,blocks,used,purse,full);
    }
}
