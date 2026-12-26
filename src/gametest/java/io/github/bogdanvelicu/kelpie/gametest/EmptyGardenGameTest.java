package io.github.bogdanvelicu.kelpie.gametest;

import io.github.bogdanvelicu.kelpie.agent.build.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.core.BlockPos;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicReference;

/** Recreate the empty Garden on live FLAT: 480x480 authoritative 5x5 plot grid, all plots cleared to one Bedrock floor.
 * World coords align to Garden -240..239; the extracted real wheat plot is the 'south' plot at x=-47..46,z=49..141,y=feet. */
public class EmptyGardenGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext c){
        if(Suites.skip("emptygarden"))return;
        Path f=Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/empty-garden/empty-garden-bedrock-480x1x480.schem");var loaded=SchematicLoader.load(f);check(loaded.ok(),"empty garden template load failed "+loaded.reason());var bp=loaded.schematic();check(bp.width()==480&&bp.height()==1&&bp.length()==480,"template dims wrong");
        try(TestSingleplayerContext world=c.worldBuilder().create()){
            world.getConnection().waitForChunksRender();int[] p=c.computeOnClient(mc->new int[]{mc.player.getBlockX(),mc.player.getBlockY(),mc.player.getBlockZ()});int originX=-240,originY=p[1]-1,originZ=-240;
            log("building empty Garden Bedrock floor at world x=-240..239,y="+originY+",z=-240..239; player feet="+p[1]);
            AtomicReference<GroveStagedBuildHarness.Result> ref=new AtomicReference<>();long start=System.nanoTime();
            world.getServer().runOnServer(s->{ref.set(GroveStagedBuildHarness.executeBulkFixture(s.overworld(),bp,originX,originY,originZ));});
            long ms=(System.nanoTime()-start)/1_000_000;
            GroveStagedBuildHarness.Result r=ref.get();
            if(r==null)throw new AssertionError("empty garden harness returned null");
            var d=r.finalDiff();log("EMPTY GARDEN result stages="+r.stages()+" cells="+r.cells()+" nonAirApplied="+r.nonAirApplied()+" exact="+d.exact()+" footprintCells="+d.footprintCells()+" nonAirExpected="+d.nonAirExpected()+" mismatches="+d.mismatches()+" missing="+d.missing()+" extra="+d.extra()+" elapsedMs="+ms);
            check(r.stages()==1&&r.cells()==230400&&r.nonAirApplied()==230400,"unexpected plan totals");check(d.exact()&&d.footprintCells()==230400&&d.nonAirExpected()==230400,"empty garden verification not exact");
            boolean samples=world.getServer().computeOnServer(s->{var w=s.overworld();return w.getBlockState(new BlockPos(-240,originY,-240)).is(net.minecraft.world.level.block.Blocks.BEDROCK)&&w.getBlockState(new BlockPos(239,originY,239)).is(net.minecraft.world.level.block.Blocks.BEDROCK)&&w.getBlockState(new BlockPos(-47,originY,49)).is(net.minecraft.world.level.block.Blocks.BEDROCK)&&w.getBlockState(new BlockPos(0,originY+1,0)).isAir()&&w.getBlockState(new BlockPos(-47,originY+10,142)).isAir();});check(samples,"empty garden samples wrong");
            log("PASS empty Garden recreated live on FLAT: 480x480 cleared plot grid,230400 Bedrock blocks only, all air above; authoritative plot size96 (5x5=25 plots), world coords -240..239. Extracted real wheat module is south plot x=-47..46,z=49..141 relative to origin y="+p[1]+"; 1-block margins to plot bounds -48..47,48..143. No Grove farm build placed in this empty-world test.");
        }
    }
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}private static void log(String s){System.out.println("[gametest][emptygarden] "+s);}
}
