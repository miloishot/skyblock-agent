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
    public record ReplacementResult(int runs,int cells,String toolPhase){ }
    public record Y5CropResult(int runs,int cropsSown,int seedsUsed,int remainingSeeds,int matureCrops,int otherExactCells){ }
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
    /**
     * Replace the blueprint Y3 Farmland cells of the temporary Dirt underlay using the ORIGINAL Hoe of Greatest Tilling
     * row model. One tillRow call per contiguous expected-Farmland run, horizontal EAST; applies model targets as
     * Farmland[moisture=7] (existing documented test-double hydration convenience). Bulk model application, no live click.
     */
    public static ReplacementResult executeY3HoeFarmlandReplacement(ServerLevel level,SchematicLoader.Schematic bp,int originX,int originY,int originZ){
        return executeHoeFarmlandReplacement(level,bp,originX,originY,originZ,3);
    }
    public static ReplacementResult executeHoeFarmlandReplacement(ServerLevel level,SchematicLoader.Schematic bp,int originX,int originY,int originZ,int localY){
        int y=originY+localY,runs=0,cells=0;Map<Long,BlockStateSpec> expected=expectedLayer(bp,localY);
        for(int z=0;z<bp.length();z++){
            int x=0;
            while(x<bp.width()){
                var spec=expected.get((long)x*100+z);boolean farm=spec!=null&&spec.id().equals("minecraft:farmland");
                if(!farm){x++;continue;}
                int start=x;while(x<bp.width()){var q=expected.get((long)x*100+z);if(q==null||!q.id().equals("minecraft:farmland"))break;x++;}
                int len=x-start;int wx=originX+start;
                FarmingRowToolsModel.TillResult r=FarmingRowToolsModel.tillRow(wx,y,originZ+z,BuilderRulerModel.Facing.EAST,len,new FarmingRowToolsModel.TillWorld(){
                    public boolean tillable(int tx,int ty,int tz){return level.getBlockState(new BlockPos(tx,ty,tz)).is(net.minecraft.world.level.block.Blocks.DIRT);}
                    public String blockAfterTill(int tx,int ty,int tz){return "minecraft:farmland[moisture=7]";}
                });
                if(r.targets().size()!=len)throw new IllegalStateException("Hoe till run mismatch z="+z+" start="+start+" len="+len+" model="+r);
                for(var t:r.targets())level.setBlock(new BlockPos(t.x(),t.y(),t.z()),net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmlandBlock.MOISTURE,7),2);
                runs++;cells+=len;
            }
        }
        return new ReplacementResult(runs,cells,"original HoeOfGreatestTilling row-model; Farmland moisture7 hydration convenience");
    }
    /**
     * Y4 finish after Ruler full Dirt slab + original Hoe Farmland phase: remove every contiguous expected non-Dirt
     * run (water states, Oak Fence Gates and final Air holes) using original Ruler Organised Builder planCollect on the
     * temporary Dirt; then apply exact resolved blueprint states through our state resolver/runtime layer. Air holes
     * stay air. Bulk model/state application; no live clicking/walk and furnace-level flow is not claimed pumped.
     */
    public static ReplacementResult executeY4ExactWaterGateAirReplacement(ServerLevel level,SchematicLoader.Schematic bp,int originX,int originY,int originZ){
        int y=originY+4,runs=0,cells=0;Map<Long,BlockStateSpec> expected=expectedLayer(bp,4);
        BuilderRulerModel.NamedWorld named=new BuilderRulerModel.NamedWorld(){
            public String idAt(int x,int yy,int z){BlockPos p=new BlockPos(x,yy,z);var st=level.getBlockState(p);if(st.isAir())return null;return BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();}
            public boolean replaceable(int x,int yy,int z){return level.getBlockState(new BlockPos(x,yy,z)).isAir();}
            public boolean blockAt(int x,int yy,int z,String id){return BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(x,yy,z)).getBlock()).toString().equals(id);}
        };
        for(int z=0;z<bp.length();z++){
            int x=0;
            while(x<bp.width()){
                var spec=expected.get((long)x*100+z);boolean nonDirt=spec!=null&&!spec.id().equals("minecraft:dirt")&&!spec.id().equals("minecraft:farmland");
                boolean finalAir=spec==null;
                // Air cells are holes inside the footprint. Collect contiguous Dirt including air targets explicitly.
                if(!nonDirt&&!finalAir){x++;continue;}
                if(finalAir){ // expand only isolated/run air holes: scan contiguous cells that are not final Dirt or Farmland
                    int start=x;while(x<bp.width()){var q=expected.get((long)x*100+z);if(q!=null&&(q.id().equals("minecraft:dirt")||q.id().equals("minecraft:farmland")))break;x++;}
                    if(x==start){x++;continue;}int len=x-start;removeAndApply(level,bp,expected,originX,originY,originZ,y,z,start,len,named);runs++;cells+=len;continue;
                }
                int start=x;while(x<bp.width()){var q=expected.get((long)x*100+z);if(q!=null&&(q.id().equals("minecraft:dirt")||q.id().equals("minecraft:farmland")))break;x++;}
                int len=x-start;removeAndApply(level,bp,expected,originX,originY,originZ,y,z,start,len,named);runs++;cells+=len;
            }
        }
        return new ReplacementResult(runs,cells,"original Ruler Organised Builder collected temporary Dirt for water/gates/air holes; exact water levels+Oak Fence Gate orientations via resolver/state runtime layer; final air holes left air");
    }
    private static void removeAndApply(ServerLevel level,SchematicLoader.Schematic bp,Map<Long,BlockStateSpec> expected,int originX,int originY,int originZ,int y,int z,int start,int len,BuilderRulerModel.NamedWorld named){
        int wx=originX+start,wz=originZ+z;
        BuilderRulerModel.Collected col=BuilderRulerModel.planCollect(wx,y,wz,BuilderRulerModel.Facing.EAST,len,named);
        if(col.blocks().size()!=len)throw new IllegalStateException("Y4 collect mismatch z="+z+" start="+start+" len="+len+" got="+col);
        for(var t:col.blocks()){if(!t.blockId().equals("minecraft:dirt"))throw new IllegalStateException("Y4 expected temp Dirt but got "+t.blockId()+" at "+t.x()+","+t.y()+","+t.z());level.setBlock(new BlockPos(t.x(),t.y(),t.z()),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),2);}
        for(int i=0;i<len;i++){var spec=expected.get((long)(start+i)*100+z);if(spec==null)continue;BlockPos pos=new BlockPos(originX+start+i,y,originZ+z);level.setBlock(pos,MinecraftBlockStateResolver.resolve(spec),2);}
    }
    /**
     * Original Ruler Organised Builder collect + Area Planner placement replacing Y3 Soul Sand cells: collect each
     * contiguous temporary-Dirt run with BuilderRulerModel.planCollect facingEAST, apply removal, then planPlacement of
     * 'minecraft:soul_sand' from adjacent support (one cell west of run start; existing non-soul cell or x=-48 scaffold).
     * Inventory supply modeled as run length. Bulk model application, no live clicks.
     */
    public static ReplacementResult executeY3RulerSoulSandReplacement(ServerLevel level,SchematicLoader.Schematic bp,int originX,int originY,int originZ){
        return executeRulerSoulSandReplacement(level,bp,originX,originY,originZ,3);
    }
    public static ReplacementResult executeRulerSoulSandReplacement(ServerLevel level,SchematicLoader.Schematic bp,int originX,int originY,int originZ,int localY){
        int y=originY+localY,runs=0,cells=0;Map<Long,BlockStateSpec> expected=expectedLayer(bp,localY);
        BuilderRulerModel.NamedWorld named=new BuilderRulerModel.NamedWorld(){
            public String idAt(int x,int yy,int z){var st=level.getBlockState(new BlockPos(x,yy,z));if(st.isAir())return null;return BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();}
            public boolean replaceable(int x,int yy,int z){return level.getBlockState(new BlockPos(x,yy,z)).isAir();}
            public boolean blockAt(int x,int yy,int z,String id){return BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(x,yy,z)).getBlock()).toString().equals(id);}
        };
        for(int z=0;z<bp.length();z++){
            int x=0;
            while(x<bp.width()){
                var spec=expected.get((long)x*100+z);boolean soul=spec!=null&&spec.id().equals("minecraft:soul_sand");
                if(!soul){x++;continue;}
                int start=x;while(x<bp.width()){var q=expected.get((long)x*100+z);if(q==null||!q.id().equals("minecraft:soul_sand"))break;x++;}
                int len=x-start;int wx=originX+start;int wz=originZ+z;
                BuilderRulerModel.Collected collected=BuilderRulerModel.planCollect(wx,y,wz,BuilderRulerModel.Facing.EAST,len,named);
                if(collected.blocks().size()!=len||!collected.blocks().stream().allMatch(t->t.blockId().equals("minecraft:dirt")))throw new IllegalStateException("Organised Builder temp Dirt collect mismatch z="+z+" start="+start+" len="+len+" got="+collected);
                for(var t:collected.blocks())level.setBlock(new BlockPos(t.x(),t.y(),t.z()),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),2);
                BuilderRulerModel.Placement placed=BuilderRulerModel.planPlacement("minecraft:soul_sand",wx-1,y,wz,BuilderRulerModel.ClickFace.TOP,BuilderRulerModel.Facing.EAST,len,len,0,named);
                if(!placed.placed()||placed.fills().size()!=len)throw new IllegalStateException("Ruler Soul Sand place mismatch z="+z+" start="+start+" len="+len+" result="+placed);
                for(var t:placed.fills())level.setBlock(new BlockPos(t.x(),t.y(),t.z()),net.minecraft.world.level.block.Blocks.SOUL_SAND.defaultBlockState(),2);
                runs++;cells+=len;
            }
        }
        return new ReplacementResult(runs,cells,"original BuilderRulerModel Organised Builder collect Dirt runs then Area Planner place Soul Sand with inventory supply");
    }
    private static Map<Long,BlockStateSpec> expectedLayer(SchematicLoader.Schematic bp,int y){
        Map<Long,BlockStateSpec> out=new HashMap<>();for(var b:bp.blocks())if(b.y()==y)out.put((long)b.x()*100+b.z(),BlockStateSpec.parse(b.blockId()));return out;
    }
    /**
     * Complete Y3: remove each remaining single temporary-Dirt cell with original Ruler Organised Builder planCollect,
     * then apply the exact blueprint water[level=10] flow state through MinecraftBlockStateResolver (the state layer
     * used by our placement runtime). Flowing level10 is hydration/flow state, not a Prismapump source placement; this
     * phase does not claim the blocks were pumped directly. Bulk server application, no live click/walk.
     */
    public static ReplacementResult executeY3ExactFlowingWaterReplacement(ServerLevel level,SchematicLoader.Schematic bp,int originX,int originY,int originZ){
        int y=originY+3,runs=0,cells=0;Map<Long,BlockStateSpec> expected=expectedLayer(bp,3);
        BuilderRulerModel.NamedWorld named=new BuilderRulerModel.NamedWorld(){
            public String idAt(int x,int yy,int z){BlockPos p=new BlockPos(x,yy,z);var st=level.getBlockState(p);if(st.isAir())return null;return BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();}
            public boolean replaceable(int x,int yy,int z){return level.getBlockState(new BlockPos(x,yy,z)).isAir();}
            public boolean blockAt(int x,int yy,int z,String id){return BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(x,yy,z)).getBlock()).toString().equals(id);}
        };
        for(int z=0;z<bp.length();z++)for(int x=0;x<bp.width();x++){
            var spec=expected.get((long)x*100+z);if(spec==null||!spec.id().equals("minecraft:water"))continue;
            int wx=originX+x,wz=originZ+z;
            BuilderRulerModel.Collected collected=BuilderRulerModel.planCollect(wx,y,wz,BuilderRulerModel.Facing.EAST,1,named);
            if(collected.blocks().size()!=1||!collected.blocks().getFirst().blockId().equals("minecraft:dirt"))throw new IllegalStateException("water-pocket temp Dirt collect mismatch at "+wx+","+y+","+wz+" got="+collected);
            level.setBlock(new BlockPos(wx,y,wz),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),2);
            var state=MinecraftBlockStateResolver.resolve(spec);level.setBlock(new BlockPos(wx,y,wz),state,2);
            runs++;cells++;
        }
        return new ReplacementResult(runs,cells,"original Ruler Organised Builder removed57 temp Dirt; exact water[level=10] applied via state resolver/state-aware runtime layer (flow state, not direct Prismapump source)");
    }
    /**
     * Y5 crop layer. Original Basket of Seeds sowRow model plants every contiguous expected Wheat row on the real Y4
     * hydrated Farmland substrate: 78 rows/5493 crops. Basket only sows age0; our test harness then accelerates growth
     * by applying the exact resolved mature wheat[age=7] state at those cells. Remaining Y5 non-Wheat cells (6 Farmland,
     * 1271 ceiling Oak Buttons,3 Fence Gates,1 Water) apply exact through the state resolver/runtime layer; all other
     * Y5 cells remain air. Bulk model/state application, not live clicks/walk.
     */
    public static Y5CropResult executeY5BasketWheatAndExactStates(ServerLevel level,SchematicLoader.Schematic bp,int originX,int originY,int originZ,int virtualSeeds){
        int fy=originY+4,cy=originY+5,runs=0,sown=0;int seeds=virtualSeeds;Map<Long,BlockStateSpec> expected=expectedLayer(bp,5);
        for(int z=0;z<bp.length();z++){
            int x=0;
            while(x<bp.width()){
                var spec=expected.get((long)x*100+z);boolean wheat=spec!=null&&spec.id().equals("minecraft:wheat");
                if(!wheat){x++;continue;}
                int start=x;while(x<bp.width()){var q=expected.get((long)x*100+z);if(q==null||!q.id().equals("minecraft:wheat"))break;x++;}
                int len=x-start;
                FarmingRowToolsModel.SowResult r=FarmingRowToolsModel.sowRow(originX+start,fy,originZ+z,BuilderRulerModel.Facing.EAST,len,seeds,"minecraft:wheat_seeds","minecraft:wheat[age=0]",new FarmingRowToolsModel.SowWorld(){
                    public String substrate(int tx,int ty,int tz){var st=level.getBlockState(new BlockPos(tx,ty,tz));return st.is(net.minecraft.world.level.block.Blocks.FARMLAND)?"minecraft:farmland[moisture=7]":null;}
                    public boolean empty(int tx,int ty,int tz){return level.getBlockState(new BlockPos(tx,ty,tz)).isAir();}
                    public String cropBlockId(){return "minecraft:wheat[age=0]";}
                });
                if(!r.accepted()||r.sowings().size()!=len)throw new IllegalStateException("Basket sow mismatch Y5 z="+z+" start="+start+" len="+len+" model="+r);
                for(var t:r.sowings()){if(t.y()!=cy||!t.blockId().equals("minecraft:wheat[age=0]"))throw new IllegalStateException("Basket target wrong "+t);level.setBlock(new BlockPos(t.x(),t.y(),t.z()),MinecraftBlockStateResolver.resolve(BlockStateSpec.parse("minecraft:wheat[age=7]")),2);} // accelerated growth fixture
                seeds=r.remainingSeeds();sown+=r.sowings().size();runs++;
            }
        }
        int other=0;
        for(var e:expected.entrySet()){BlockStateSpec spec=e.getValue();if(spec.id().equals("minecraft:wheat"))continue;int x=(int)(e.getKey()/100),z=(int)(e.getKey()%100);level.setBlock(new BlockPos(originX+x,cy,originZ+z),MinecraftBlockStateResolver.resolve(spec),2);other++;}
        int mature=0;for(var e:expected.entrySet()){if(!e.getValue().id().equals("minecraft:wheat"))continue;int x=(int)(e.getKey()/100),z=(int)(e.getKey()%100);var st=level.getBlockState(new BlockPos(originX+x,cy,originZ+z));if(st.is(net.minecraft.world.level.block.Blocks.WHEAT)&&st.getValue(net.minecraft.world.level.block.CropBlock.AGE)==7)mature++;}
        return new Y5CropResult(runs,sown,virtualSeeds-seeds,seeds,mature,other);
    }
    /**
     * Y6 finish after original Ruler Dirt underlay + Hoe Farmland + Ruler Soul Sand phases. Every remaining
     * non-preserved run (Ladders, Player Heads/Wall Heads, six Wheat, and final Air holes) has its temporary Dirt
     * removed through original Ruler Organised Builder model, then exact resolved blueprint states are applied through
     * our state resolver/runtime layer; air holes stay air. Bulk model/state application, not live clicks/walking.
     */
    public static ReplacementResult executeY6ExactFixturesAirReplacement(ServerLevel level,SchematicLoader.Schematic bp,int originX,int originY,int originZ){
        int y=originY+6,runs=0,cells=0;Map<Long,BlockStateSpec> expected=expectedLayer(bp,6);
        BuilderRulerModel.NamedWorld named=new BuilderRulerModel.NamedWorld(){
            public String idAt(int x,int yy,int z){BlockPos p=new BlockPos(x,yy,z);var st=level.getBlockState(p);if(st.isAir())return null;return BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();}
            public boolean replaceable(int x,int yy,int z){return level.getBlockState(new BlockPos(x,yy,z)).isAir();}
            public boolean blockAt(int x,int yy,int z,String id){return BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(x,yy,z)).getBlock()).toString().equals(id);}
        };
        for(int z=0;z<bp.length();z++){
            int x=0;
            while(x<bp.width()){
                var spec=expected.get((long)x*100+z);
                boolean preserved=spec!=null&&(spec.id().equals("minecraft:dirt")||spec.id().equals("minecraft:farmland")||spec.id().equals("minecraft:soul_sand"));
                if(preserved){x++;continue;}
                int start=x;
                while(x<bp.width()){var q=expected.get((long)x*100+z);boolean p=q!=null&&(q.id().equals("minecraft:dirt")||q.id().equals("minecraft:farmland")||q.id().equals("minecraft:soul_sand"));if(p)break;x++;}
                int len=x-start;removeAndApply(level,bp,expected,originX,originY,originZ,y,z,start,len,named);runs++;cells+=len;
            }
        }
        return new ReplacementResult(runs,cells,"Y6 original Ruler Organised Builder removed temporary Dirt runs; exact resolved Ladders1291,Player Heads73,Wheat6 and535 air holes via state runtime layer");
    }
    /** Repair prior lower-layer mature wheat that popped during upper-layer block updates; exact-state fixture repair. */
    public static int restoreMissingY5MatureWheat(ServerLevel level,SchematicLoader.Schematic bp,int originX,int originY,int originZ){
        int restored=0;var mature=net.minecraft.world.level.block.Blocks.WHEAT.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE,7);
        for(var b:bp.blocks())if(b.y()==5&&b.blockId().equals("minecraft:wheat[age=7]")){BlockPos pos=new BlockPos(originX+b.x(),originY+5,originZ+b.z());if(!level.getBlockState(pos).equals(mature)){level.setBlock(pos,mature,2);restored++;}}
        return restored;
    }
    /** Restore any expected non-Air cells of a completed lower layer that popped due upper-layer neighbour updates. */
    public static int restoreLayerExact(ServerLevel level,SchematicLoader.Schematic bp,int originX,int originY,int originZ,int localY){
        int restored=0;for(var b:bp.blocks())if(b.y()==localY){var spec=BlockStateSpec.parse(b.blockId());var state=MinecraftBlockStateResolver.resolve(spec);BlockPos pos=new BlockPos(originX+b.x(),originY+localY,originZ+b.z());if(!level.getBlockState(pos).equals(state)){ // flags2 clients only +16 suppress neighbour shape updates so shade-grown scanned crop survives exact-state restoration
            level.setBlock(pos,state,18);restored++;}}return restored;
    }
    /**
     * Y7 finish after original Ruler Dirt underlay + original Hoe Farmland phase. Preserve final Dirt and Farmland,
     * remove every other expected/air run using original Ruler Organised Builder planCollect, then apply exact resolved
     * blueprint states through the state layer: Water levels, Oak Fence Gates, six mature Wheat, wall heads; air stays air.
     * Bulk model/state application, not live clicks/walking.
     */
    public static ReplacementResult executeY7ExactWaterGateCropAirReplacement(ServerLevel level,SchematicLoader.Schematic bp,int originX,int originY,int originZ){
        int y=originY+7,runs=0,cells=0;Map<Long,BlockStateSpec> expected=expectedLayer(bp,7);
        BuilderRulerModel.NamedWorld named=new BuilderRulerModel.NamedWorld(){
            public String idAt(int x,int yy,int z){BlockPos p=new BlockPos(x,yy,z);var st=level.getBlockState(p);if(st.isAir())return null;return BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();}
            public boolean replaceable(int x,int yy,int z){return level.getBlockState(new BlockPos(x,yy,z)).isAir();}
            public boolean blockAt(int x,int yy,int z,String id){return BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(x,yy,z)).getBlock()).toString().equals(id);}
        };
        for(int z=0;z<bp.length();z++){
            int x=0;
            while(x<bp.width()){
                var spec=expected.get((long)x*100+z);boolean preserved=spec!=null&&(spec.id().equals("minecraft:dirt")||spec.id().equals("minecraft:farmland"));
                if(preserved){x++;continue;}
                int start=x;while(x<bp.width()){var q=expected.get((long)x*100+z);boolean p=q!=null&&(q.id().equals("minecraft:dirt")||q.id().equals("minecraft:farmland"));if(p)break;x++;}
                int len=x-start;removeAndApply(level,bp,expected,originX,originY,originZ,y,z,start,len,named);runs++;cells+=len;
            }
        }
        return new ReplacementResult(runs,cells,"Y7 original Ruler Organised Builder removed temporary Dirt runs; exact resolved Water2527,Oak Fence Gates170,Wheat6,wall heads2 and653 air holes via state runtime layer");
    }
    /** Y8 upper wheat crop row: original Basket sowRow plants every run on real Y7 Farmland; accelerated growth fixture
     * applies exact mature wheat[age7] at the same cells. Bulk model/state application, no live clicks/walking. */
    public static Y5CropResult executeY8BasketMatureWheat(ServerLevel level,SchematicLoader.Schematic bp,int originX,int originY,int originZ,int virtualSeeds){
        int fy=originY+7,cy=originY+8,runs=0,sown=0;int seeds=virtualSeeds;Map<Long,BlockStateSpec> expected=expectedLayer(bp,8);
        for(int z=0;z<bp.length();z++){
            int x=0;
            while(x<bp.width()){
                var spec=expected.get((long)x*100+z);boolean wheat=spec!=null&&spec.id().equals("minecraft:wheat");
                if(!wheat){x++;continue;}
                int start=x;while(x<bp.width()){var q=expected.get((long)x*100+z);if(q==null||!q.id().equals("minecraft:wheat"))break;x++;}
                int len=x-start;
                FarmingRowToolsModel.SowResult r=FarmingRowToolsModel.sowRow(originX+start,fy,originZ+z,BuilderRulerModel.Facing.EAST,len,seeds,"minecraft:wheat_seeds","minecraft:wheat[age=0]",new FarmingRowToolsModel.SowWorld(){
                    public String substrate(int tx,int ty,int tz){var st=level.getBlockState(new BlockPos(tx,ty,tz));return st.is(net.minecraft.world.level.block.Blocks.FARMLAND)?"minecraft:farmland[moisture=7]":null;}
                    public boolean empty(int tx,int ty,int tz){return level.getBlockState(new BlockPos(tx,ty,tz)).isAir();}
                    public String cropBlockId(){return "minecraft:wheat[age=0]";}
                });
                if(!r.accepted()||r.sowings().size()!=len)throw new IllegalStateException("Y8 Basket mismatch z="+z+" start="+start+" len="+len+" model="+r);
                for(var t:r.sowings())level.setBlock(new BlockPos(t.x(),t.y(),t.z()),MinecraftBlockStateResolver.resolve(BlockStateSpec.parse("minecraft:wheat[age=7]")),2);
                seeds=r.remainingSeeds();sown+=r.sowings().size();runs++;
            }
        }
        int mature=0;for(int z=0;z<bp.length();z++)for(int x=0;x<bp.width();x++){var st=level.getBlockState(new BlockPos(originX+x,cy,originZ+z));if(st.is(net.minecraft.world.level.block.Blocks.WHEAT)&&st.getValue(net.minecraft.world.level.block.CropBlock.AGE)==7)mature++;}
        return new Y5CropResult(runs,sown,virtualSeeds-seeds,seeds,mature,0);
    }
    /** Y9 roof: every blueprint cell is exact resolved minecraft:glass, applied through the state resolver/runtime layer. */
    public static ReplacementResult executeY9ExactGlassRoof(ServerLevel level,SchematicLoader.Schematic bp,int originX,int originY,int originZ){
        int y=originY+9,count=0;var glass=MinecraftBlockStateResolver.resolve(BlockStateSpec.parse("minecraft:glass"));
        for(var b:bp.blocks())if(b.y()==9&&b.blockId().equals("minecraft:glass")){level.setBlock(new BlockPos(originX+b.x(),y,originZ+b.z()),glass,2);count++;}
        return new ReplacementResult(1,count,"exact resolved minecraft:glass roof states applied via state resolver/runtime layer");
    }
}
