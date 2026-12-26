package io.github.bogdanvelicu.kelpie.gametest;

import io.github.bogdanvelicu.kelpie.agent.build.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicReference;

/** Live FLAT fixture execution + exact server-state verification of the full real GroveManDan wheat blueprint.
 * This is our BULK FIXTURE harness: it does not simulate player/tool interactions or walking. */
public class GroveBulkBlueprintGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext c){
        if(Suites.skip("groveybulk")) return;
        Path f=Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/blueprints/grove-wheat-farm.schem");
        var loaded=SchematicLoader.load(f); check(loaded.ok(),"real blueprint load failed "+loaded.reason()); var blueprint=loaded.schematic();
        try(TestSingleplayerContext world=c.worldBuilder().create()){
            world.getConnection().waitForChunksRender();
            int[] p=c.computeOnClient(mc->new int[]{mc.player.getBlockX(),mc.player.getBlockY(),mc.player.getBlockZ()});
            int originX=p[0]+8, originY=p[1], originZ=p[2];
            log("bulk fixture building real "+blueprint.width()+"x"+blueprint.height()+"x"+blueprint.length()+" blueprint at "+originX+","+originY+","+originZ+" (NOT player/tool-built)");
            long start=System.nanoTime(); AtomicReference<GroveStagedBuildHarness.Result> ref=new AtomicReference<>();
            world.getServer().runOnServer(s->{ref.set(GroveStagedBuildHarness.executeBulkFixture(s.overworld(),blueprint,originX,originY,originZ));});
            long ms=(System.nanoTime()-start)/1_000_000;
            GroveStagedBuildHarness.Result r=ref.get(); if(r==null)throw new AssertionError("harness returned null");
            check(r.stages()==10,"expected10 stages got "+r.stages()); check(r.cells()==80236,"expected80236 plan cells got "+r.cells()); check(r.nonAirApplied()==80236,"expected80236 nonair applied got "+r.nonAirApplied());
            for(var st:r.stageResults()){log("stage "+st.stage()+" Y="+st.blueprintY()+" cells="+st.cells()+" nonAir="+st.nonAirApplied()+" status="+st.verification());check(st.cells()==st.nonAirApplied(),"stage contained non-air discrepancy");}
            var d=r.finalDiff(); log("FINAL full-footprint diff exact="+d.exact()+" footprintCells="+d.footprintCells()+" nonAirExpected="+d.nonAirExpected()+" mismatches="+d.mismatches()+" missing="+d.missing()+" extra="+d.extra()+" elapsedMs="+ms);
            for(var m:d.first())log("MISMATCH "+m.x()+","+m.y()+","+m.z()+" expected="+m.expected()+" actual="+m.actual());
            check(d.exact(),"full blueprint final diff not exact: mismatches="+d.mismatches()+" missing="+d.missing()+" extra="+d.extra());
            check(d.footprintCells()==87420&&d.nonAirExpected()==80236,"unexpected footprint stats");
            log("PASS full real GroveManDan wheat blueprint reconstructed in live integrated server FLAT via bulk fixture executor, then exact full-state server snapshot matched all87420 footprint cells /80236 nonair states; NOT tool-driven construction/walk validation");
        }
    }
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);} private static void log(String s){System.out.println("[gametest][groveybulk] "+s);}
}
