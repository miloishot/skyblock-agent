package io.github.bogdanvelicu.kelpie.gametest;

import io.github.bogdanvelicu.kelpie.agent.build.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicReference;

/** Original BuilderRulerModel tool-driven prefix: Y0-2 real blueprint Dirt foundation, bulk server applied (not clicks/walk). */
public class GroveFoundationToolGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext c){
        if(Suites.skip("groveyfoundation"))return;
        Path f=Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/blueprints/grove-wheat-farm.schem");var loaded=SchematicLoader.load(f);check(loaded.ok(),"load "+loaded.reason());var bp=loaded.schematic();
        Path emptyPath=Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/empty-garden/empty-garden-bedrock-480x1x480.schem");var emptyLoaded=SchematicLoader.load(emptyPath);check(emptyLoaded.ok(),"load empty Garden "+emptyLoaded.reason());var empty=emptyLoaded.schematic();
        try(TestSingleplayerContext world=c.worldBuilder().create()){
            world.getConnection().waitForChunksRender();int[] p=c.computeOnClient(mc->new int[]{mc.player.getBlockX(),mc.player.getBlockY(),mc.player.getBlockZ()});int feet=p[1];
            // Start from our recreated empty Garden: all plots cleared, one Bedrock floor at feet-1 across authoritative -240..239.
            world.getServer().runOnServer(s->{var floor=GroveStagedBuildHarness.executeBulkFixture(s.overworld(),empty,-240,feet-1,-240);check(floor.finalDiff().exact()&&floor.nonAirApplied()==230400,"empty Garden floor not exact");});
            // Real extracted wheat plot is authoritative 'south': world x -47..46,z49..141,y feet..feet+9.
            int ox=-47,oy=feet,oz=49;
            AtomicReference<GroveStagedBuildHarness.FoundationResult> ref=new AtomicReference<>();
            world.getServer().runOnServer(s->{ref.set(GroveStagedBuildHarness.executeRulerDirtFoundationPrefix(s.overworld(),bp,ox,oy,oz,26226));});
            GroveStagedBuildHarness.FoundationResult r=ref.get();if(r==null)throw new AssertionError("no result");log("RULER MODEL bulk prefix on cleared Bedrock Garden at south world origin -47,"+feet+",49: layers="+r.layers()+" rows="+r.rows()+" footprintDirt="+r.blocks()+" coinsUsed="+r.coinsUsed()+" purseAfter="+r.virtualPurseAfter()+" exactFoundation="+r.exactFoundation());
            check(r.layers()==3&&r.rows()==279&&r.blocks()==26226&&r.coinsUsed()==26226&&r.virtualPurseAfter()==0&&r.exactFoundation(),"unexpected foundation result "+r);
            GroveBlueprintDiff.Report diff=world.getServer().computeOnServer(s->MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp));
            log("full-footprint snapshot after prefix: exact="+diff.exact()+" expectedNonAir="+diff.nonAirExpected()+" mismatches="+diff.mismatches()+" missing="+diff.missing()+" extra="+diff.extra());
            check(diff.missing()==54010&&diff.mismatches()==54010&&diff.extra()==0&&!diff.exact(),"prefix footprint mismatch stats unexpected");
            log("PASS original BuilderRulerModel with InfiniDirt-storage funding built real blueprint Y0-2 on recreated empty Bedrock Garden in authoritative south plot worldx-47..46,z49..141:279 rows x94 Dirt=26226, virtual coins26226->0, exact foundation. SCAFFOLD seeds outside module footprint (x=-48 inside plot margin) manual server fixtures. BULK MODEL APPLICATION ONLY; not live item clicks/walking, remaining7 stages, full completion or Hypixel validation.");
        }
    }
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}private static void log(String s){System.out.println("[gametest][groveyfoundation] "+s);}
}
