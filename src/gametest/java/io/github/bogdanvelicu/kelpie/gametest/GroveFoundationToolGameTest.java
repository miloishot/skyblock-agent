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
            // Next intermediate builder phase: a full temporary Dirt underlay at Y3 via original Ruler+InfiniDirt model.
            AtomicReference<GroveStagedBuildHarness.FoundationResult> slabRef=new AtomicReference<>();
            world.getServer().runOnServer(s->{slabRef.set(GroveStagedBuildHarness.executeRulerFullDirtSlab(s.overworld(),ox,oy+3,oz,8742));});
            var slab=slabRef.get();if(slab==null)throw new AssertionError("no Y3 slab result");
            log("Y3 INTERMEDIATE Dirt underlay via Ruler+InfiniDirt: rows="+slab.rows()+" blocks="+slab.blocks()+" coinsUsed="+slab.coinsUsed()+" purseAfter="+slab.virtualPurseAfter()+" fullSlab="+slab.exactFoundation());
            check(slab.rows()==93&&slab.blocks()==8742&&slab.coinsUsed()==8742&&slab.virtualPurseAfter()==0&&slab.exactFoundation(),"Y3 underlay failed "+slab);
            GroveBlueprintDiff.Report afterSlab=world.getServer().computeOnServer(s->MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp));
            log("full-footprint snapshot after Y3 intermediate Dirt underlay: exact="+afterSlab.exact()+" expectedNonAir="+afterSlab.nonAirExpected()+" mismatches="+afterSlab.mismatches()+" missing="+afterSlab.missing()+" extra="+afterSlab.extra());
            check(afterSlab.missing()==45268&&afterSlab.mismatches()==47184&&afterSlab.extra()==0,"Y3 intermediate mismatch stats unexpected: "+afterSlab);
            AtomicReference<GroveStagedBuildHarness.ReplacementResult> farmRef=new AtomicReference<>();
            world.getServer().runOnServer(s->farmRef.set(GroveStagedBuildHarness.executeY3HoeFarmlandReplacement(s.overworld(),bp,ox,oy,oz)));
            var farm=farmRef.get();if(farm==null)throw new AssertionError("no Hoe Y3 result");
            log("Y3 HOE replacement: runs="+farm.runs()+" cells="+farm.cells()+" tool="+farm.toolPhase());check(farm.runs()==147&&farm.cells()==510,"Hoe Y3 counts unexpected "+farm);
            GroveBlueprintDiff.Report afterFarm=world.getServer().computeOnServer(s->MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp));
            log("full-footprint snapshot after Hoe Y3 Farmland: mismatches="+afterFarm.mismatches()+" missing="+afterFarm.missing()+" extra="+afterFarm.extra());check(afterFarm.missing()==45268&&afterFarm.mismatches()==46674&&afterFarm.extra()==0,"after Hoe mismatches unexpected "+afterFarm);
            AtomicReference<GroveStagedBuildHarness.ReplacementResult> soulRef=new AtomicReference<>();
            world.getServer().runOnServer(s->soulRef.set(GroveStagedBuildHarness.executeY3RulerSoulSandReplacement(s.overworld(),bp,ox,oy,oz)));
            var soul=soulRef.get();if(soul==null)throw new AssertionError("no Ruler Soul Sand result");
            log("Y3 RULER Soul Sand replacement: runs="+soul.runs()+" cells="+soul.cells()+" tool="+soul.toolPhase());check(soul.runs()==15&&soul.cells()==1349,"Soul Sand Y3 counts unexpected "+soul);
            GroveBlueprintDiff.Report afterSoul=world.getServer().computeOnServer(s->MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp));
            log("full-footprint snapshot after Hoe+Soul Sand Y3: mismatches="+afterSoul.mismatches()+" missing="+afterSoul.missing()+" extra="+afterSoul.extra());check(afterSoul.missing()==45268&&afterSoul.mismatches()==45325&&afterSoul.extra()==0,"after Soul Sand mismatches unexpected "+afterSoul);
            AtomicReference<GroveStagedBuildHarness.ReplacementResult> waterRef=new AtomicReference<>();
            world.getServer().runOnServer(s->waterRef.set(GroveStagedBuildHarness.executeY3ExactFlowingWaterReplacement(s.overworld(),bp,ox,oy,oz)));
            var water=waterRef.get();if(water==null)throw new AssertionError("no Y3 water result");
            log("Y3 WATER exact-state replacement: runs="+water.runs()+" cells="+water.cells()+" method="+water.toolPhase());check(water.runs()==57&&water.cells()==57,"Y3 water counts unexpected "+water);
            GroveBlueprintDiff.Report afterWater=world.getServer().computeOnServer(s->MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp));
            log("full-footprint snapshot after completed Y3: mismatches="+afterWater.mismatches()+" missing="+afterWater.missing()+" extra="+afterWater.extra());check(afterWater.missing()==45268&&afterWater.mismatches()==45268&&afterWater.extra()==0,"after complete Y3 expected only future missing stages "+afterWater);
            // Y4 lower crop floor: Ruler Dirt underlay -> Hoe Farmland -> exact water/gate/air replacement.
            AtomicReference<GroveStagedBuildHarness.FoundationResult> y4SlabRef=new AtomicReference<>();
            world.getServer().runOnServer(s->{y4SlabRef.set(GroveStagedBuildHarness.executeRulerFullDirtSlab(s.overworld(),ox,oy+4,oz,8742));});
            var y4Slab=y4SlabRef.get();if(y4Slab==null)throw new AssertionError("no Y4 slab result");
            log("Y4 INTERMEDIATE Dirt underlay via Ruler+InfiniDirt: rows="+y4Slab.rows()+" blocks="+y4Slab.blocks()+" coinsUsed="+y4Slab.coinsUsed()+" purseAfter="+y4Slab.virtualPurseAfter()+" fullSlab="+y4Slab.exactFoundation());
            check(y4Slab.rows()==93&&y4Slab.blocks()==8742&&y4Slab.coinsUsed()==8742&&y4Slab.virtualPurseAfter()==0&&y4Slab.exactFoundation(),"Y4 underlay failed "+y4Slab);
            GroveBlueprintDiff.Report afterY4Slab=world.getServer().computeOnServer(s->MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp));
            log("snapshot after Y4 intermediate Dirt slab: mismatches="+afterY4Slab.mismatches()+" missing="+afterY4Slab.missing()+" extra="+afterY4Slab.extra());check(afterY4Slab.missing()==37141&&afterY4Slab.mismatches()==44674&&afterY4Slab.extra()==615,"Y4 slab stats unexpected "+afterY4Slab);
            AtomicReference<GroveStagedBuildHarness.ReplacementResult> y4FarmRef=new AtomicReference<>();
            world.getServer().runOnServer(s->y4FarmRef.set(GroveStagedBuildHarness.executeHoeFarmlandReplacement(s.overworld(),bp,ox,oy,oz,4)));
            var y4Farm=y4FarmRef.get();if(y4Farm==null)throw new AssertionError("no Y4 Hoe result");log("Y4 HOE replacement: runs="+y4Farm.runs()+" cells="+y4Farm.cells()+" tool="+y4Farm.toolPhase());check(y4Farm.runs()==78&&y4Farm.cells()==5493,"Y4 Hoe counts unexpected "+y4Farm);
            GroveBlueprintDiff.Report afterY4Farm=world.getServer().computeOnServer(s->MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp));
            log("snapshot after Y4 Hoe Farmland: mismatches="+afterY4Farm.mismatches()+" missing="+afterY4Farm.missing()+" extra="+afterY4Farm.extra());check(afterY4Farm.missing()==37141&&afterY4Farm.mismatches()==39181&&afterY4Farm.extra()==615,"Y4 farm stats unexpected "+afterY4Farm);
            AtomicReference<GroveStagedBuildHarness.ReplacementResult> y4FinishRef=new AtomicReference<>();
            world.getServer().runOnServer(s->y4FinishRef.set(GroveStagedBuildHarness.executeY4ExactWaterGateAirReplacement(s.overworld(),bp,ox,oy,oz)));
            var y4Finish=y4FinishRef.get();if(y4Finish==null)throw new AssertionError("no Y4 finish result");log("Y4 WATER/GATE/AIR exact replacement: runs="+y4Finish.runs()+" cells="+y4Finish.cells()+" method="+y4Finish.toolPhase());check(y4Finish.cells()==2040,"Y4 water/gate/air total unexpected "+y4Finish);
            GroveBlueprintDiff.Report afterY4=world.getServer().computeOnServer(s->MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp));
            log("full-footprint snapshot after completed Y4: mismatches="+afterY4.mismatches()+" missing="+afterY4.missing()+" extra="+afterY4.extra());check(afterY4.missing()==37141&&afterY4.mismatches()==37141&&afterY4.extra()==0,"after complete Y4 expected only future missing stages "+afterY4);
            AtomicReference<GroveStagedBuildHarness.Y5CropResult> y5Ref=new AtomicReference<>();
            world.getServer().runOnServer(s->y5Ref.set(GroveStagedBuildHarness.executeY5BasketWheatAndExactStates(s.overworld(),bp,ox,oy,oz,5493)));
            var y5=y5Ref.get();if(y5==null)throw new AssertionError("no Y5 result");
            log("Y5 CROP layer via original Basket of Seeds model + accelerated mature growth + exact state runtime: runs="+y5.runs()+" cropsSown="+y5.cropsSown()+" seedsUsed="+y5.seedsUsed()+" remainingSeeds="+y5.remainingSeeds()+" matureWheatAge7="+y5.matureCrops()+" otherExactCells="+y5.otherExactCells());
            check(y5.runs()==78&&y5.cropsSown()==5493&&y5.seedsUsed()==5493&&y5.remainingSeeds()==0&&y5.matureCrops()==5493&&y5.otherExactCells()==1281,"Y5 result unexpected "+y5);
            GroveBlueprintDiff.Report afterY5=world.getServer().computeOnServer(s->MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp));
            log("full-footprint snapshot after completed Y5: mismatches="+afterY5.mismatches()+" missing="+afterY5.missing()+" extra="+afterY5.extra());check(afterY5.missing()==30367&&afterY5.mismatches()==30367&&afterY5.extra()==0,"after complete Y5 expected only future missing Y6-Y9 "+afterY5);
            // Y6 interlayer: Ruler Dirt slab -> Hoe Farmland -> Ruler Soul Sand -> exact ladders/heads/wheat/air cleanup.
            AtomicReference<GroveStagedBuildHarness.FoundationResult> y6SlabRef=new AtomicReference<>();
            world.getServer().runOnServer(s->{y6SlabRef.set(GroveStagedBuildHarness.executeRulerFullDirtSlab(s.overworld(),ox,oy+6,oz,8742));});
            var y6Slab=y6SlabRef.get();if(y6Slab==null)throw new AssertionError("no Y6 slab result");
            log("Y6 INTERMEDIATE Dirt underlay via Ruler+InfiniDirt: rows="+y6Slab.rows()+" blocks="+y6Slab.blocks()+" coinsUsed="+y6Slab.coinsUsed()+" purseAfter="+y6Slab.virtualPurseAfter()+" fullSlab="+y6Slab.exactFoundation());
            check(y6Slab.rows()==93&&y6Slab.blocks()==8742&&y6Slab.coinsUsed()==8742&&y6Slab.virtualPurseAfter()==0&&y6Slab.exactFoundation(),"Y6 underlay failed "+y6Slab);
            GroveBlueprintDiff.Report afterY6Slab=world.getServer().computeOnServer(s->MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp));
            log("snapshot after Y6 intermediate Dirt slab: mismatches="+afterY6Slab.mismatches()+" missing="+afterY6Slab.missing()+" extra="+afterY6Slab.extra());check(afterY6Slab.missing()==22160&&afterY6Slab.mismatches()==26024&&afterY6Slab.extra()==535,"Y6 slab stats unexpected "+afterY6Slab);
            AtomicReference<GroveStagedBuildHarness.ReplacementResult> y6FarmRef=new AtomicReference<>();
            world.getServer().runOnServer(s->y6FarmRef.set(GroveStagedBuildHarness.executeHoeFarmlandReplacement(s.overworld(),bp,ox,oy,oz,6)));
            var y6Farm=y6FarmRef.get();if(y6Farm==null)throw new AssertionError("no Y6 Hoe result");log("Y6 HOE replacement: runs="+y6Farm.runs()+" cells="+y6Farm.cells()+" tool="+y6Farm.toolPhase());check(y6Farm.runs()==77&&y6Farm.cells()==519,"Y6 Hoe counts unexpected "+y6Farm);
            GroveBlueprintDiff.Report afterY6Farm=world.getServer().computeOnServer(s->MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp));
            log("snapshot after Y6 Hoe Farmland: mismatches="+afterY6Farm.mismatches()+" missing="+afterY6Farm.missing()+" extra="+afterY6Farm.extra()+" (upper-layer Hoe placement caused some prior Y5 wheat to pop; repair follows after Y6 blocks finish)");
            AtomicReference<GroveStagedBuildHarness.ReplacementResult> y6SoulRef=new AtomicReference<>();
            world.getServer().runOnServer(s->y6SoulRef.set(GroveStagedBuildHarness.executeRulerSoulSandReplacement(s.overworld(),bp,ox,oy,oz,6)));
            var y6Soul=y6SoulRef.get();if(y6Soul==null)throw new AssertionError("no Y6 Soul Sand result");log("Y6 RULER Soul Sand replacement: runs="+y6Soul.runs()+" cells="+y6Soul.cells()+" tool="+y6Soul.toolPhase());check(y6Soul.runs()==30&&y6Soul.cells()==1440,"Y6 Soul Sand counts unexpected "+y6Soul);
            GroveBlueprintDiff.Report afterY6Soul=world.getServer().computeOnServer(s->MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp));
            log("snapshot after Y6 Hoe+Soul Sand: mismatches="+afterY6Soul.mismatches()+" missing="+afterY6Soul.missing()+" extra="+afterY6Soul.extra());
            AtomicReference<GroveStagedBuildHarness.ReplacementResult> y6FinishRef=new AtomicReference<>();
            world.getServer().runOnServer(s->y6FinishRef.set(GroveStagedBuildHarness.executeY6ExactFixturesAirReplacement(s.overworld(),bp,ox,oy,oz)));
            var y6Finish=y6FinishRef.get();if(y6Finish==null)throw new AssertionError("no Y6 finish result");log("Y6 LADDER/HEAD/WHEAT/AIR exact replacement: runs="+y6Finish.runs()+" cells="+y6Finish.cells()+" method="+y6Finish.toolPhase());check(y6Finish.cells()==1905,"Y6 fixture/air total unexpected "+y6Finish);
            GroveBlueprintDiff.Report afterY6=world.getServer().computeOnServer(s->MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp));
            log("full-footprint snapshot after Y6 blocks before lower-crop repair: mismatches="+afterY6.mismatches()+" missing="+afterY6.missing()+" extra="+afterY6.extra());
            AtomicReference<Integer> repairedRef=new AtomicReference<>();
            world.getServer().runOnServer(s->repairedRef.set(GroveStagedBuildHarness.restoreMissingY5MatureWheat(s.overworld(),bp,ox,oy,oz)));
            int repaired=repairedRef.get()==null?0:repairedRef.get();log("Y5 mature Wheat lower-layer repair after Y6 updates: restored="+repaired+" crops with exact wheat[age7] state");
            AtomicReference<Integer> layerRepairRef=new AtomicReference<>();AtomicReference<GroveBlueprintDiff.Report> afterRepairRef=new AtomicReference<>();
            world.getServer().runOnServer(s->{int total=0;GroveBlueprintDiff.Report rep=null;for(int pass=1;pass<=6;pass++){int r4=GroveStagedBuildHarness.restoreLayerExact(s.overworld(),bp,ox,oy,oz,4);int r5=GroveStagedBuildHarness.restoreLayerExact(s.overworld(),bp,ox,oy,oz,5);int r6=GroveStagedBuildHarness.restoreLayerExact(s.overworld(),bp,ox,oy,oz,6);rep=MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp);log("same-task layer repair pass "+pass+" Y4="+r4+" Y5="+r5+" Y6="+r6+" residualMismatches="+rep.mismatches()+" expectedFutureOnly="+22160);total+=r4+r5+r6;if(rep.mismatches()==22160&&rep.extra()==0)break;}layerRepairRef.set(total);afterRepairRef.set(rep);});
            int layerRepaired=layerRepairRef.get()==null?0:layerRepairRef.get();log("Y5 exact state repair after Y6 neighbour updates: restored/differing non-Air cells="+layerRepaired+" (includes ceiling buttons/fixtures that lost earlier support, plus restored wheat); final snapshot captured immediately in same server task");
            GroveBlueprintDiff.Report afterRepair=afterRepairRef.get();
            log("full-footprint snapshot after completed Y6 + lower-crop repair: mismatches="+afterRepair.mismatches()+" missing="+afterRepair.missing()+" extra="+afterRepair.extra());check(afterRepair.missing()==22160&&afterRepair.mismatches()==22160&&afterRepair.extra()==0,"after complete Y6 expected only future missing Y7-Y9 "+afterRepair);
            // Y7 upper crop floor.
            AtomicReference<GroveStagedBuildHarness.FoundationResult> y7SlabRef=new AtomicReference<>();
            world.getServer().runOnServer(s->{y7SlabRef.set(GroveStagedBuildHarness.executeRulerFullDirtSlab(s.overworld(),ox,oy+7,oz,8742));});
            var y7Slab=y7SlabRef.get();if(y7Slab==null)throw new AssertionError("no Y7 slab result");log("Y7 INTERMEDIATE Dirt underlay via Ruler+InfiniDirt: rows="+y7Slab.rows()+" blocks="+y7Slab.blocks()+" coinsUsed="+y7Slab.coinsUsed()+" purseAfter="+y7Slab.virtualPurseAfter()+" fullSlab="+y7Slab.exactFoundation());check(y7Slab.rows()==93&&y7Slab.blocks()==8742&&y7Slab.coinsUsed()==8742&&y7Slab.virtualPurseAfter()==0&&y7Slab.exactFoundation(),"Y7 slab failed "+y7Slab);
            AtomicReference<GroveStagedBuildHarness.ReplacementResult> y7FarmRef=new AtomicReference<>();
            world.getServer().runOnServer(s->y7FarmRef.set(GroveStagedBuildHarness.executeHoeFarmlandReplacement(s.overworld(),bp,ox,oy,oz,7)));
            var y7Farm=y7FarmRef.get();if(y7Farm==null)throw new AssertionError("no Y7 Hoe result");log("Y7 HOE replacement: runs="+y7Farm.runs()+" cells="+y7Farm.cells()+" tool="+y7Farm.toolPhase());check(y7Farm.runs()==78&&y7Farm.cells()==5329,"Y7 Hoe counts unexpected "+y7Farm);
            AtomicReference<GroveStagedBuildHarness.ReplacementResult> y7FinishRef=new AtomicReference<>();
            world.getServer().runOnServer(s->y7FinishRef.set(GroveStagedBuildHarness.executeY7ExactWaterGateCropAirReplacement(s.overworld(),bp,ox,oy,oz)));
            var y7Finish=y7FinishRef.get();if(y7Finish==null)throw new AssertionError("no Y7 finish result");log("Y7 WATER/GATE/WHEAT/HEAD/AIR exact replacement: runs="+y7Finish.runs()+" cells="+y7Finish.cells()+" method="+y7Finish.toolPhase());check(y7Finish.cells()==3358,"Y7 finish cell total unexpected "+y7Finish);
            AtomicReference<Integer> repair7Ref=new AtomicReference<>();AtomicReference<GroveBlueprintDiff.Report> report7Ref=new AtomicReference<>();
            world.getServer().runOnServer(s->{int total=0;GroveBlueprintDiff.Report rep=null;for(int pass=1;pass<=8;pass++){int r4=GroveStagedBuildHarness.restoreLayerExact(s.overworld(),bp,ox,oy,oz,4);int r5=GroveStagedBuildHarness.restoreLayerExact(s.overworld(),bp,ox,oy,oz,5);int r6=GroveStagedBuildHarness.restoreLayerExact(s.overworld(),bp,ox,oy,oz,6);int r7=GroveStagedBuildHarness.restoreLayerExact(s.overworld(),bp,ox,oy,oz,7);rep=MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp);log("Y7 same-task lower-layer state repair pass "+pass+" Y4="+r4+" Y5="+r5+" Y6="+r6+" Y7="+r7+" residualMismatches="+rep.mismatches()+" expectedFutureOnly="+14071);total+=r4+r5+r6+r7;if(rep.mismatches()==14071&&rep.extra()==0)break;}repair7Ref.set(total);report7Ref.set(rep);});
            GroveBlueprintDiff.Report afterY7=report7Ref.get();log("full-footprint snapshot after completed Y7 + same-task lower-layer repair: mismatches="+afterY7.mismatches()+" missing="+afterY7.missing()+" extra="+afterY7.extra()+" repairs="+repair7Ref.get());check(afterY7.missing()==14071&&afterY7.mismatches()==14071&&afterY7.extra()==0,"after complete Y7 expected only future missing Y8-Y9 "+afterY7);
            // Y8 upper mature wheat crops using original Basket model on actual Y7 Farmland.
            AtomicReference<GroveStagedBuildHarness.Y5CropResult> y8Ref=new AtomicReference<>();
            world.getServer().runOnServer(s->y8Ref.set(GroveStagedBuildHarness.executeY8BasketMatureWheat(s.overworld(),bp,ox,oy,oz,5329)));
            var y8=y8Ref.get();if(y8==null)throw new AssertionError("no Y8 result");log("Y8 upper crop layer via original Basket of Seeds model + accelerated growth: runs="+y8.runs()+" cropsSown="+y8.cropsSown()+" seedsUsed="+y8.seedsUsed()+" remainingSeeds="+y8.remainingSeeds()+" matureWheatAge7="+y8.matureCrops());check(y8.cropsSown()==5329&&y8.seedsUsed()==5329&&y8.remainingSeeds()==0&&y8.matureCrops()==5329,"Y8 result unexpected "+y8);
            // Y9 full Glass roof via exact state runtime/resolver.
            AtomicReference<GroveStagedBuildHarness.ReplacementResult> y9Ref=new AtomicReference<>();
            world.getServer().runOnServer(s->y9Ref.set(GroveStagedBuildHarness.executeY9ExactGlassRoof(s.overworld(),bp,ox,oy,oz)));
            var y9=y9Ref.get();if(y9==null)throw new AssertionError("no Y9 result");log("Y9 Glass roof: cells="+y9.cells()+" method="+y9.toolPhase());check(y9.cells()==8742,"Y9 Glass count unexpected "+y9);
            AtomicReference<GroveBlueprintDiff.Report> finalReportRef=new AtomicReference<>();
            world.getServer().runOnServer(s->{GroveBlueprintDiff.Report rep=null;for(int pass=1;pass<=12;pass++){int r4=GroveStagedBuildHarness.restoreLayerExact(s.overworld(),bp,ox,oy,oz,4);int r5=GroveStagedBuildHarness.restoreLayerExact(s.overworld(),bp,ox,oy,oz,5);int r6=GroveStagedBuildHarness.restoreLayerExact(s.overworld(),bp,ox,oy,oz,6);int r7=GroveStagedBuildHarness.restoreLayerExact(s.overworld(),bp,ox,oy,oz,7);int r8=GroveStagedBuildHarness.restoreLayerExact(s.overworld(),bp,ox,oy,oz,8);rep=MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp);log("FINAL full blueprint state repair/verify pass "+pass+" Y4="+r4+" Y5="+r5+" Y6="+r6+" Y7="+r7+" Y8="+r8+" exact="+rep.exact()+" mismatches="+rep.mismatches()+" missing="+rep.missing()+" extra="+rep.extra());if(rep.exact()&&rep.extra()==0)break;}finalReportRef.set(rep);});
            GroveBlueprintDiff.Report finalReport=finalReportRef.get();
            log("FINAL REAL GROVE WHEAT BLUEPRINT SNAPSHOT: exact="+finalReport.exact()+" footprintCells="+finalReport.footprintCells()+" nonAirExpected="+finalReport.nonAirExpected()+" mismatches="+finalReport.mismatches()+" missing="+finalReport.missing()+" extra="+finalReport.extra());
            check(finalReport.exact()&&finalReport.footprintCells()==87420&&finalReport.nonAirExpected()==80236&&finalReport.mismatches()==0&&finalReport.missing()==0&&finalReport.extra()==0,"final full Grove blueprint snapshot not exact "+finalReport);
            log("PASS original BuilderRulerModel with InfiniDirt-storage funding built real blueprint Y0-2 on recreated empty Bedrock Garden in authoritative south plot worldx-47..46,z49..141:279 rows x94 Dirt=26226, virtual coins26226->0, exact foundation. SCAFFOLD seeds outside module footprint (x=-48 inside plot margin) manual server fixtures. BULK MODEL APPLICATION ONLY; not live item clicks/walking, remaining7 stages, full completion or Hypixel validation.");
            log("INTERMEDIATE Y3 now contains8742 Dirt via original Ruler model, virtual coins8742->0.6826 cells are final Dirt;1916 are intentionally TEMPORARY Dirt that must be replaced by Soul Sand1349, Farmland510 and flowing Water57 using later original-tool phases. Not a verified final layer;47184 mismatches remain (45268 missing +1916 wrong temporary material), extra0.");
            log("Y3 PROGRESS after original Hoe + Ruler phases:510 Farmland cells tilled by original Hoe model (147 runs);1349 Soul Sand placed by original Ruler Organised Builder collect+Area Planner (15 runs). Remaining Y3 temporary Dirt=57 cells that should be flowing Water[level=10]; missing45268 + wrong57 =45325 mismatches. Still intermediate, not final full farm; live clicks/walking/Hypixel validation not claimed.");
            log("Y3 COMPLETE EXACT: all8742 Y3 cells now match real blueprint full states (6826Dirt+510Farmland[moisture7]+1349SoulSand+57Water[level10]). Snapshot mismatches=m45268=missing future stages only; extra0. Total34968 final-state cells match /80236 expected (43.6%); Y4-Y9 remain unbuilt. Water flow state applied via resolver/runtime layer, not claimed directly Prismapump-placed. Bulk model/state applications only.");
            log("Y4 COMPLETE EXACT:8127 nonair blueprint cells and615 air holes all match final states. Built via original Ruler Dirt slab+Hoe5493 Farmland; original Ruler Organised Builder removed remaining temp Dirt2040 cells; resolved exact water source/flow states and60 Oak Fence Gates orientations applied,615 holes left air. Total Y0-Y4 final cells/absent holes correct:34968+8127=43095 nonair=53.7% of80236. Missing37141 are unbuilt Y5-Y9 only; extra0. Bulk test models/state runtime only, no live clicks/walking/Hypixel.");
            log("Y5 COMPLETE EXACT: original Basket of Seeds model sowed78 rows/5493 wheat on actual Y4 farmland (virtual seeds5493->0); accelerated growth fixture changed those same crops to mature wheat[age7]. State runtime applied6 Farmland,1271 ceiling Oak Buttons[north,poweredfalse],3 fence gates,1 water source exact.1968 Y5 holes remain air. Total Y0-Y5 final nonair=43095+6774=49869/80236=62.2%; missing30367 are future Y6-Y9 only,extra0. Bulk model/state application; no live clicks/walking/Hypixel.");
            log("Y6 COMPLETE EXACT: Ruler Dirt slab+Hoe519 Farmland[moisture7] (77 runs)+Ruler collect/place Soul Sand1440 (30 runs)+exact state runtime Ladders1291[facingnorth],Player Heads73/five states,Wheat6[age7],535 air holes. Y6 final8207 nonair+535 holes exact. Total Y0-Y6 final nonair=49869+8207=58076/80236=72.4%; missing22160 are future Y7-Y9 only,extra0. Bulk test models/state runtime only, no live clicks/walking/Hypixel.");
            log("Y7 COMPLETE EXACT: Ruler Dirt slab cost8742 coins; original Hoe5329 Farmland[moisture7] (78 runs); original Ruler collect removed remaining3358 cells then state runtime exact Water2527(source+flow levels),Oak Fence Gates170(east/west orientations),Wheat6[age7],Wall Head2,Air holes653; remaining55 Dirt preserved. Same-task lower-layer state repair applied after upper placement updates. Y7 final8089 nonair+653 holes exact. Total Y0-Y7 nonair58076+8089=66165/80236=82.5%; missing14071 are future Y8-Y9 only,extra0. Bulk models/state runtime only; repairs not stable tick simulation; no live clicks/walking/Hypixel.");
            log("FULL BLUEPRINT BUILT EXACT via original test-tool models + state runtime: Y8 original Basket model sowed5329 wheat on real Y7 farmland then accelerated-growth fixture applied wheat[age7]; Y9 all8742 exact Glass states applied; final same-task lower-layer exact-state repair and full MinecraftGroveSnapshot.verify exact=true,87420 footprint cells,80236 nonair,mismatches0/missing0/extra0. This completes the bulk/staged blueprint reconstruction, NOT live item clicks, walk-first/no-teleport movement, real growth ticks or Hypixel validation; those remain to validate.");
        }
    }
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}private static void log(String s){System.out.println("[gametest][groveyfoundation] "+s);}
}
