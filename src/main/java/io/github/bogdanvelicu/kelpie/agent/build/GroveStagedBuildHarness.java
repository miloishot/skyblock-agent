package io.github.bogdanvelicu.kelpie.agent.build;

import net.minecraft.core.BlockPos;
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
}
