# SkyAgent changes over Kelpie

This file records modifications made in the private SkyAgent fork. Upstream release notes stay in [CHANGELOG.md](CHANGELOG.md).

## Unreleased

### Handoff branch: live player-action Grove foundation route (WIP) + compact verified evidence - 2026-12-26

- Added GroveLiveFoundationRouteGameTest suite grovelivefoundation as first REAL player-action route attempt on recreated empty Bedrock Garden south plot. It prepares only empty Garden fixture then uses normal PathExecutor walking with FlyToStand fallback, live crosshair/reach checks and actual client useItemOn of our original labelled InfiniDirt/Ruler test items to place scaffold Dirt and94-block east rows. Current evidenced partial: full Y0 layer completed live (93 InfiniDirt scaffold clicks +93 Ruler rows =8742 footprint Dirt, purse26505->17670). Y1 returns/fly/hybrid navigation and first scaffold placement occur, but Ruler TOP aiming still fails because camera hits scaffold west face; route test not passing yet. Added hybrid navigation requested: walk first, FlyToStand normal flight fallback if walk path fails (no teleport). Added docs/grove-verification compact snapshot: real and empty Garden schem, plot grid/metadata, creator route translation, all6 transcript txt, layer sheet, full foundation/final build logs, Replenish/lane/harvest logs. Large videos/visualizer remain local old docs outside git. Earlier main 896aee3bd already contains full staged exact blueprint build + tests + tool models. Branch intended for draft PR/WIP handoff to new session.

### Live walk+attack Replenish lane fixture PASS (with limitations) - 2026-12-26

- Registered/committed ReplenishLaneGameTest suite grovelane. PASS37s: real client normal FORWARD hold at fixed yaw0/pitch15 plus held ATTACK with original Replenish test tool walked23.92 blocks through22-crop mature wheat lane; server observed21 harvest/replant events, consumed21 replacement inventory seeds (inventory count also rose from vanilla harvested seed drops,53 at end),20 replanted age0 crops retained at release. One last edge crop missed and one replanted crop transiently destroyed by still-held fixture attack. Pitch15 deliberate fixture adaptation: observed Part1 pitch6 did not intersect crop hitbox in simplified lane setup. No fly/teleport input used. Single lane fixture only, NOT full real-farm movement route, not real Hypixel enchant/item. Full suite/build previously passed1m11s after full exact blueprint.

### FULL real GroveManDan wheat blueprint constructed EXACT via staged original test-tool models + state runtime - 2026-12-26

- Added executeY8BasketMatureWheat and executeY9ExactGlassRoof. GroveFoundationToolGameTest PASS39s on recreated empty Bedrock Garden south plot world origin-47,-60,49: Y8 original Basket sowRow model78 runs/5329 wheat on actual Y7 Farmland virtual seeds5329->0 then accelerated growth fixture wheat[age7]=5329. Y9 state runtime exact resolved8742 Glass. Final same-server-task repair/verify pass Y4-8 repairs0 exact=true mismatch0/missing0/extra0. FINAL:87420 footprint cells,80236 nonAir,0 mismatches/0missing/0extra, all10 stages Y0-Y9 built. Achieved via our original labelled tool models (Ruler/InfiniDirt,Hoe,Basket), exact state resolver/runtime for fixtures/flow, repair flags for shade/update effects. STILL NOT live item clicks, walk-first/no-teleport construction, real tick growth/harvest stability or Hypixel validation; harvest parked. Evidence docs/verification/grove-foundation-tool-live.log. Goal remains active for live player/tool-driven validation.

### Y7 upper crop floor COMPLETE EXACT - 2026-12-26

- Added executeY7ExactWaterGateCropAirReplacement. GroveFoundationToolGameTest PASS40s: Y7 Ruler Dirt underlay8742 via InfiniDirt coins8742->0; original Hoe78 runs5329 Farmland[moisture7]; original Ruler collected92 runs3358 cells (water2527 incl sources/flows,170 fence gates east/west,6 wheat,2 wall heads,653 final air holes), preserved55 Dirt. State runtime exact applied water levels/gates/wheat[age7]/wall heads; air left air. Same-task layer repair pass Y4-6=0,Y7=6 restored tied wheat then final snapshot mismatches=missing=14071 only futureY8-Y9,extra0. Y7 final8089 nonair+653 holes exact. Y0-Y7 final nonair66165/80236=82.5%; remaining14071 Y8+Y9. Log docs/verification/grove-foundation-tool-live.log. Bulk original models/state runtime only; repair is exact-state fixture restore not stable tick proof; no live clicks/walking/Hypixel. Full farm not yet complete.

### Y6 interlayer COMPLETE EXACT (with same-task lower-layer state repair) - 2026-12-26

- Added generalized executeRulerSoulSandReplacement(localY) and executeY6ExactFixturesAirReplacement/restoreLayerExact. GroveFoundationToolGameTest PASS34s: Y6 Ruler Dirt underlay8742 via InfiniDirt coins8742->0; original Hoe77 runs519 Farmland; original Ruler collect+place30 runs1440 Soul Sand; Ruler collect remaining81 runs1905 cells then state runtime exact Ladders1291[facingnorth/waterloggedfalse],PlayerHead states73 total,Wheat6[age7],Air holes535. Upper-layer placement/neighbour-light updates popped some earlier Y5 crops/buttons and6 tied Y6 wheat; repairLayerExact flags2+16 (suppress neighbour shape updates) restores validated real blueprint states. Final same-server-task repair/snapshot: Y4 repairs0,Y5=1460,Y6=6 then mismatches=missing=22160 only futureY7-9,extra0. Y6 exact8207 nonair+535 holes. Y0-Y6 final nonair58076/80236=72.4%; remaining22160 Y7-9. Log docs/verification/grove-foundation-tool-live.log. HONEST: repaired lower-layer states via exact-state fixture restore, not stable growth/tick simulation; bulk original models/state runtime only, no live clicks/walking/Hypixel. Full farm not complete.

### Y5 crop+fixture layer COMPLETE EXACT - 2026-12-26

- Added GroveStagedBuildHarness.executeY5BasketWheatAndExactStates + Y5CropResult. Uses original FarmingRowToolsModel.sowRow Basket of Seeds on actual Y4 Farmland substrate:78 wheat runs/5493 crops, virtual seeds5493->0. Basket sows age0; harness accelerates growth by applying exact resolved mature wheat[age7] at same cells. Applied remaining Y5 nonwheat states through resolver/state runtime:6 Farmland,1271 ceiling Oak Buttons faceceil/north/poweredfalse,3 Fence Gates,1 Water source;1968 holes remain air. GroveFoundationToolGameTest live PASS40s: matureWheatAge7=5493 otherExactCells1281; snapshot mismatches=missing=30367 only future Y6-Y9, extra0. Total Y0-Y5 final nonair49869/80236=62.2%; six of10 layers complete. Bulk original test model/state runtime only, no live clicks/walking/Hypixel; growth acceleration fixture explicit. Log docs/verification/grove-foundation-tool-live.log.

### Y4 lower crop floor COMPLETE EXACT - 2026-12-26

- Generalized executeHoeFarmlandReplacement(localY); added executeY4ExactWaterGateAirReplacement using original Ruler planCollect to remove remaining temporary Dirt runs then exact resolved water levels/fence-gate states, leaving final air holes air. GroveFoundationToolGameTest live PASS40s: Y4 Ruler slab8742 Dirt cost8742coins->0; snapshot interim mismatches44674/missing37141/extra615. Hoe78 runs5493 Farmland -> mismatches39181. Final replacement92 runs2040 cells (water1365 incl source1251/level1 57/level2 57; gates60 orientations; air holes615) -> mismatches37141=missing37141 only extra0. Y4 exact8127 nonair+615 holes. Y0-Y4 all final states;43095/80236 nonair=53.7% correct; remaining37141 are Y5-Y9 unbuilt only. Water/gates applied via resolver/state runtime layer; not all directly placed by Prismapump/live tool clicks/walking. Bulk model/state applications only. Log docs/verification/grove-foundation-tool-live.log.

### Y3 layer COMPLETE EXACT - 2026-12-26

- Added GroveStagedBuildHarness.executeY3ExactFlowingWaterReplacement: original Ruler planCollect Organised Builder removes each of57 temporary single-Dirt cells, then exact blueprint water[level10] resolved via MinecraftBlockStateResolver/state runtime layer set server-side. PASS live gametest:57 removed/applied; final snapshot after Y3 mismatches45268=missing45268 (all future stages), extra0. Y3 full8742 states exact:6826Dirt+510Farmland[moisture7]+1349SoulSand+57Water[level10]. Total34968/80236 final cells correct=43.6%; Y0-Y3 complete, Y4-Y9 unbuilt. Water level10 flow-state application not claimed directly Prismapump-source placed. Bulk test models/state runtime only, no live clicks/walking/Hypixel. Log docs/verification/grove-foundation-tool-live.log.

### Y3 Farmland and Soul Sand built by original Hoe/Ruler phases - 2026-12-26

- Added GroveStagedBuildHarness.executeY3HoeFarmlandReplacement: scans real blueprint Y3 contiguous Farmland runs, calls original FarmingRowToolsModel.tillRow EAST per run, applies Farmland[moisture7] test-double hydration. PASS live gametest:147 runs/510 cells; snapshot mismatches47184->46674. Added executeY3RulerSoulSandReplacement: original BuilderRulerModel.planCollect Organised Collector removes each temp Dirt run (15 runs1349 cells), then original planPlacement Area Planner places Soul Sand with inventory supply; server verified. Snapshot mismatches46674->45325; remaining wrong temporary Dirt57 (should flow Water[level10]) + missing45268 future stages; extra0. Y3 now exact6826Dirt+510Farmland+1349SoulSand=8685/8742;34911 of80236 final cells match (43.5%). PASS36s log docs/verification/grove-foundation-tool-live.log. Bulk original model applications only, not live clicks/walking/Hypixel; full farm not complete.

### Y3 Dirt underlay via original BuilderRuler+InfiniDirt model - intermediate - 2026-12-26

- Added GroveStagedBuildHarness.executeRulerFullDirtSlab and extended GroveFoundationToolGameTest: after verified Y0-2, original Ruler model fills93 rows x94 temporary Dirt at Y3 with stored InfiniDirt funding8742 coins8742->0. PASS: Y0-2 rows279+26226 blocks, plus Y3 rows93+8742 blocks = total34968 Dirt placed; server snapshot missing45268,mismatches47184,extra0. Of Y3,6826 are final correct Dirt and1916 are intentionally TEMPORARY Dirt needing replacement:SoulSand1349+Farmland510+Waterlevel10 57. Not verified final; remaining stages unbuilt. Tool-model bulk application, not live clicks/walking/Hypixel.

### Ruler-model foundation relocated onto recreated empty Garden at authoritative south plot - 2026-12-26

- Updated GroveFoundationToolGameTest groveyfoundation to first recreate empty Garden Bedrock floor via bulk fixture at worldx-240..239,y=-61,z-240..239 (exact230400), then run original BuilderRulerModel/InfiniDirt prefix at authoritative south plot world origin x=-47,y=-60,z=49. PASS36s: layers3 rows279 footprintDirt26226 coins26226->0 exactFoundation=true; module diff missing54010 extra0. Scaffold Dirt atx=-48 lies outside94x93 module footprint inside1-block plot margin; manual scaffold fixture. Tool-model bulk application only, no live clicks/walking; remaining7 stages unbuilt. Log docs/verification/grove-foundation-tool-live.log.

### Authoritative Garden plot size96 + live empty all-Bedrock Garden template - 2026-12-26

- IMPORTANT CORRECTION from fetched upstream Swofty configuration/skyblock/garden/plots.yml at05609c1b: Garden world480x480 min-240..max239, plot_size96, exactly5x5=25 named plots; our earlier80x80/6x6 grid was WRONG. Scan-local0..479 = world-240..239 offset+240. Extracted wheat quadrant is authoritative plot south bounds worldx-48..47,z48..143, module atx-47..46,z49..141 (1-block margins). Nether wart=south_west, potatoes=south_outer_west, carrots=south_far. Sugar cane spans south_east+south_outer_east; sunflower spans north_east+east; giant red mushroom farm spans north+central. Updated tools/garden_plot_grid.py to96/5x5 authoritativeIDs and regenerated docs/verification/grove-plot-grid. Real south stats10834 wheat,9216glass; matches extraction.
- Added tools/generate_empty_garden.py outputs docs/verification/empty-garden/empty-garden-bedrock-480x1x480.schem (Sponge v2,230400 bedrock only;368bytes compressed), garden-plots-96.csv/json with world/local bounds/IDs, empty-garden-plot-grid.png. New EmptyGardenGameTest suite emptygarden creates FLAT and applies template through bulk fixture executor at worldx-240..239,y=-61,z-240..239: PASS34s, stages1,cells230400,nonAir230400, exact=true,footprint230400,mismatches0,missing0,extra0; elapsed2604ms. Samples corners Bedrock, air above; log docs/verification/empty-garden-live.log. This is our cleared empty Garden test world/template (Bedrock floor) for future tool-driven build; NOT actual Hypixel Garden or a Grove farm build. House/build layout in real Hypixel uses96-grid; actual Hypixel world may differ beyond upstream recreation config.

### Original BuilderRulerModel tool-driven Dirt foundation prefix LIVE PASS - 2026-12-26

- Added GroveStagedBuildHarness.executeRulerDirtFoundationPrefix(ServerLevel,real blueprint,origin,virtualPurse): for each Y0-2 layer and each93 rows, temporary outside-footprint Dirt scaffold at x=originX-1 seeds row; calls original BuilderRulerModel.planPlacementWithInfiniDirt EAST length94 with zero ordinary Dirt inventory/storage, stored InfiniDirt=true, virtual purse; applies returned fills Dirt server. New GroveFoundationToolGameTest suite groveyfoundation PASS30s: layers3 rows279 footprint Dirt26226 coins26226->0 exactFoundation=true; full snapshot expectedNonAir80236 mismatches54010 missing54010 extra0 (remaining stages not built). Log docs/verification/grove-foundation-tool-live.log. HONEST SCOPE: this is original Ruler MODEL bulk server application for foundation only, scaffolding seed outside footprint manual; NOT actual live item clicks/player movement/walk-first, NOT full blueprint (only Y0-2 of10 stages), not full completion or Hypixel validation. Harvest lane test parked/uncommitted as user requested build first. Part3build transcripts available; Part1build transcription finished (need read).

### Part 1 farming HUD exact angle evidence - 2026-12-26

- Extracted corrected top-left HUD time-series from usage82eA5N99Yro every10s: active-farming frames show Blocks/s20.0 with Yaw0.00 Pitch6.00 (creator states do not change angle). Added OBSERVED_ACTIVE_HUD_YAW_DEGREES0, PITCH6, BPS20 constants and test. This is observed active-farming HUD evidence, not a claim that all plots/crops use same yaw; Part2 yaw135 speed350 and Part3 yaw26.57/+90=116.57 speed259 from transcripts. Full build transcriptions Part2/3 done; Part1build transcription running due earlier .mp4/.webm mismatch.

### LIVE original Replenish test-tool auto-replant PASS - 2026-12-26

- Whisper transcribed all6 videos: 3 usage transcripts + Part2build9Mm8mTmMXhI14976 chars + Part3buildDT0CftYSKUE12831 chars; Part1build y5 ID was mp4 extension so transcription script missed it (noted). Added GroveHarvestRouteInstructions/SuperfarmSpecialFarmInstructions/SuperfarmMushroomFarmInstructions and tests (transcript-derived state/instruction models only). New ReplenishLiveGameTest suite replenishlive: actual client left-click attack on mature Wheat at reachable target; server PlayerBlockBreakEvents.AFTER sees original test-tool named Replenish Test Hoe, model ReplenishHarvestModel harvests mature age7 with inventory seeds2, real server setBlock WHEAT[age0], consumes1 inventory seed. PASS41s: server retained age0, inventory2->1, one event. Log docs/verification/replenish-live.log. Original labelled test implementation, NOT real Hypixel enchant/item and not full movement route.
- Research upstream Swofty read-only refs/upstream/master05609c1b and refs/upstream/garden-pr7529f8518659: only actual Garden tool ability is BuildersWandAbility GRAND_ARCHITECT, connected-face extrusion max164 same material as clicked origin, inventory blocks only, no stored InfiniDirt/Ruler/Basket/Hoe/Prismapump/Pouch gameplay; other garden-tool names appear only in static GUIAnita snippet/display or ItemType. Upstream is Minestom server recreation, not drop-in singleplayer garden-items mod. NEU/SkyHanni/Skydex found are overlays/planning/macros not actual singleplayer tool implementations.

### LIVE Replenish fixture simulation over full real Grove farm + exact usage-video instructions - 2026-12-26

- Whisper large-v3-turbo transcribed all3 short usage videos to docs/verification/transcripts. Part1 82eA5N99Yro: Speed387, Depth Strider2, hold W+break, do not change angle, either direction (creator starts right), ~20 BPS, stop at end or max pests; before leaving mid-run stop at pose + setspawn, Etherwarp roof/top kill pests, /warp garden returns with correct angle/resume; potato/netherwart/carrot same. Part2 bhkTvVuCTJo: Sunflower/Moonflower/Wild Rose/Sugarcane speed350; middle of Soul Sand block (not edge); yaw135, pitch near0; bind Walk Forward+Strafe Right+Sprint same key, Attack/Destroy another key (creator F); walks45deg; at end swap to S walk backwards while break; swap to A; most loop alternating combined key/A; past carpets swap to A; setspawn for pest return; pest collection hold A cancels strafe right; start at trapdoors. Part3 _kyyeeEf1ME Mushroom: start bottom row, staircase; yaw26.57 or +90=116.57 creator case; pitch0; speed cap259; ~20BPS; with trapdoors behind hold S, staircase rises/farms from side still20BPS down, then W; alternate W/S; pests stop+setspawn, TP plot (creator plot1), Etherwarp twice lands middle.
- Added pure GroveHarvestRouteInstructions state machine + passing test (loadout387/DS2, holdW/break/fixed angle, advance progress, pest stop requires setspawn then Etherwarp/roof/warp resume without losing progress/direction/angle, finish). Added SuperfarmSpecialFarmInstructions + test (350/yaw135/pitch near0/combined key/S/A loop/crops). Added SuperfarmMushroomFarmInstructions + test (259/26.57/116.57/pitch0/20BPS/S then W alternate/pests setspawn+TP plot+Etherwarp twice). These are transcript-derived instruction models, NOT live movement/key-bind injection.
- Added GroveHarvestFixtureGameTest suite groveharvestfixture: builds full exact real blueprint fixture (80236 blocks), then applies ReplenishHarvestModel outcomes server-side across all10834 mature wheat in ordered work-list order: inventory replacements10834->0, every crop state server-verified young age0=10834/mature age7=0. PASS37s log docs/verification/grove-harvest-fixture-live.log. Direct server state fixture simulation only; NOT live player tool break/enchant or verified movement route.

### LIVE full real Grove blueprint fixture reconstruction + exact server snapshot PASS - 2026-12-26

- Added GroveStagedBuildHarness.executeBulkFixture(ServerLevel,blueprint,origin): stage-by-stage applies exact resolved states from verified GroveBuildPlan, caches20 resolved states, flags2, then MinecraftGroveSnapshot.verify. New GroveBulkBlueprintGameTest suite groveybulk creates FLAT integrated-server world, origin8,-60,0, executes all10 stages. PASS30s: stage cell counts8742,8742,8742,8742,8127,6774,8207,8089,5329,8742 (total80236); final diff exact=true footprintCells87420 nonAirExpected80236 mismatches0 missing0 extra0 elapsedMs332; log docs/verification/grove-bulk-live.log. IMPORTANT: this is our BULK FIXTURE executor (direct server setBlock) proving full blueprint encoding/staging/final-state snapshot verification; it is NOT player/tool-driven, not walk-first/no-teleport, no original tool implementations used to construct it, and not Hypixel validation. Original tool-driven staged FLAT harness and live Replenish harvest route remain pending.

### Server footprint snapshot adapter for real blueprint verification - 2026-12-26

- Added MinecraftGroveSnapshot.capture(ServerLevel,origin,width,height,length) iterating actual server block states, canonicalizing real id/properties lowercase; verify(level,origin,blueprint) feeds snapshot to GroveBlueprintDiff.compare. Both26.2/26.4 compile. Not yet live-tested/called against build; comparator itself tested.

### Full-footprint Grove final-state comparator tested - 2026-12-26

- Added GroveBlueprintDiff.compare(real schematic,width,height,length,actual map local coords to canonical full states; absent=air). Report exact,total footprint87420,expected nonair80236,mismatch/missing/extra counts and first32 mismatches. Test real blueprint against its own exported world map exact; mutation glass roof->dirt, remove foundation dirt, add gold in originally air cell yields3 mismatches,1missing,1extra and specific roof mismatch. Pure comparison helper only; not yet wired to live ServerLevel final snapshot.

### Executable Grove blueprint build plan PASS - 2026-12-26

- Added GroveBuildPlan.fromSchematic producing10 ordered stages (one per blueprintY) of state-aware cells sorted z then x; total80236. GroveBuildPlanTest PASS against real grove-wheat-farm.schem: stage sizes8742,8742,8742,8742,8127,6774,8207,8089,5329,8742; every cell y matches; roof all glass; interlayer y6 contains north ladder; crop/button layer y5 contains ceiling oak button exact states; ordering. This is staged harness work-list; full live build still pending.

### Fixture-state runtime placement checks PASS (synthetic nearby observations) - 2026-12-26

- New FixtureStatePlacementGameTest suite fixturestates: actual server runtime StateAwarePlacementRuntime placed and confirmed immediate exact states for real blueprint Ladder[facing=north,waterlogged=false], Oak Button[face=ceiling,facing=north,powered=false], four open Oak Fence Gate orientations, Player Head rotation4, Player Wall Head facing west/powered. Observed BlockHitResults constructed at actual support faces within acting player reach; these fixture observations are synthetic for component checks, NOT actual crosshair for those states (actual-crosshair live verification covers Glass only). PASS33s log fixture-states-live.log. Retained state after neighboring updates not reasserted. Full blueprint build still pending.

### LIVE state-aware Glass placement PASS - 2026-12-26

- New StateAwarePlacementGameTest suite stateplacement: real crosshair UP on Stone support top within reach, observed BlockHitResult passed to StateAwarePlacementRuntime.place server-side; exact minecraft:glass placed at adjacent target and server verified. Negative: target two blocks above support with same observed face rejected target_not_adjacent_to_observed_face, no second block. PASS34s log state-placement-live.log. Glass only; Ladder/ceiling Button/FenceGate/Heads state-aware physical placement tests still pending. Not full blueprint build yet.

### State-aware placement runtime adapter added - 2026-12-26

- Added StateAwarePlacementRuntime.place(ServerLevel,ServerPlayer,target,BlockStateSpec,observed BlockHitResult): requires observed clicked block adjacent to target and eye within4.5, target air/worldborder, resolves exact state through MinecraftBlockStateResolver, applies setBlockAndUpdate and confirms retained state. Original labelled test adapter, not vanilla survival placement semantics/Hypixel item. Both26.2 and26.4 compile. Not yet exercised live by a gametest for Glass/Ladder/Button/FenceGate/Heads; staged blueprint build still pending.

### LIVE Minecraft registry state resolver PASS - 2026-12-26

- Added MinecraftBlockStateResolver resolving BlockStateSpec against real BuiltInRegistries.BLOCK default states and Property values. BlockStateResolverGameTest stateruntime loaded real grove-wheat-farm.schem and resolved all20 unique nonair states against live Minecraft26.2 registry: Dirt, farmland[moisture7], glass, ladder[facing=north,waterlogged=false], oak_button[face=ceiling,facing=north,powered=false], four open fence-gate orientations, player/wall head rotation/facing states, soul sand, water levels0/1/2/10, wheat[age7]. Assertions compare all resolved property values lowercase to blueprint properties. PASS25s log state-runtime.log. This is state resolver foundation; actual physical live placement of fixture states/player interactions not yet implemented.

### Replenish harvest-cycle model - 2026-12-26

- Wiki facts: Replenish auto-replants mature Wheat/Carrot/Potato/Nether Wart/Cocoa when broken, consuming replacement item from inventory. Added pure ReplenishHarvestModel: mature crop + tool enchant + supply -> broke, auto-replant age0, consume1; immature not broken; empty supply leaves soil empty; no enchant manual replant needed. Test includes full10834 wheat sweep requiring10834 seeds, all replanted inventory0. This models harvest cycle, not standalone Basket sowing. Pure model only; live harvest movement/tool enchant test pending.

### Trusted full block-state key parser for real blueprint - 2026-12-26

- Added BlockStateSpec.parse/canonical for schematic palette keys id[prop=value,...] sorted; validates duplicates/unterminated/empty. Test on all80236 entries of real grove-wheat-farm.schem:20 unique nonair canonical states,19300+ property-bearing; validates oak button ceiling/north/powered=false,ladder facing,malformed rejection. Enables live placement mapping for glass/ladders/buttons/fence gates/heads; not yet live built.

### Grove real blueprint construction-stage summary and exact counts - 2026-12-26

- Added GrovePlotPlan.summarize(SchematicLoader.Schematic) and GrovePlotPlanTest on real extracted grove-wheat-farm.schem. Verified94x10x93,80236 nonair: foundation Dirt26226, interlayer Dirt12968, interlayer Soul Sand2789, hydrated Farmland11857, Wheat10834, Glass roof8742, Water total3950 (3779 source+171 flowing), Ladders1291, Oak Buttons1271, Fence Gates233, Player Heads75, no unknown block category;9 ordered construction stages. This is exact real GroveManDan wheat blueprint planning data, not yet live-built.

### Real Grove wheat plot layer architecture decoded - 2026-12-26

- Extracted exact wheat quadrant grove-wheat-farm.schem94x10x93,80236 nonair. Decoded Y layers: Y0-2 full Dirt foundation8742 each; Y3 mixed dirt/soulsand/farmland/water; Y4 lower farmland5493/water1365/dirt1209/gates60; Y5 mature wheat5493/buttons1271; Y6 interlayer dirt4878/soulsand1440/farmland519/ladders1291; Y7 upper farmland5329/water2527/gates170; Y8 mature wheat5329; Y9 full glass roof8742.21 full-state palette incl hydrated farmland,age7 wheat,trap/button/gate orientation,heads. Report docs/verification/grove-wheat-farm-layer-analysis.md. This is proper two-level glass-roofed GroveManDan module; old minimal prototype superseded. Not built FLAT yet; needs glass/ladder/button/fence-gate placement support and exact-state plan.

### Evidence-based farm guesses for real GroveManDan scan - 2026-12-26

- Added tools/grove_scan_classifier.py dense per-crop XZ clustering gap3 min100 columns; real scan classifies into four large shared-layout plots: guess1 nether wart x97..190 z289..381 6029 crop cols; guess2 wheat x193..286 z289..381 6034; guess3 potatoes x97..190 z385..477 5999; guess4 carrots x193..286 z385..477 6033. Each region palette/y-count report farm-guesses.txt; boxes rendered farm-guesses.png and linked in index.html. Decorative scattered crops ignored. Not yet final verified blueprint/build.

### Visual analyzer for GroveManDan scan - 2026-12-26

- Added tools/grove_scan_visualizer.py reading exported block TSV (933317 blocks) and rendering per-Y 480x480 layers, four crop-type overlays and shared-layout quadrant overlay plus interactive index.html layer selector. Outputs docs/verification/grove-scan-visualizer (37 files). Crop overlay reveals four large contiguous farm regions around x100..180/190..275,z290..470: nether wart top-left, wheat top-right, potato/carrot bottom quadrants; small scattered decorative crops elsewhere. Not yet final farm classification/build. GroveManDanScanInspectTest exports TSV for this.

### User GroveManDan-gardenscan received and loaded - 2026-12-26

- Found C:/Users/USER/AppData/Roaming/.minecraft/schematics/GroveManDan-gardenscan.litematic (214444 bytes), copied to docs/verification/scans, SHA2563541EADC...CDEF3. Raised LitematicaLoader nonair cap250k->2.5M (bounded). Real scan loads:480x31x480,933317 non-air. Palette includes29196 soul_sand,10835 carrots age7,10801 potatoes age7,10837 nether_wart age3,10856 wheat age7,quartz/permanent blocks, trapdoors,stairs,41453 water source plus flows. Report docs/verification/grove-gardenscan-inspection.txt. First naive GardenSchematicAnalyzer with signature XZ components gives241 fragments due decorative quartz/stairs/trapdoors and rows split by non-signature blocks; not yet proper plot categorization. Need tune analyzer to real scan. Goal resumed. Not built yet.

### LIVE Hoe/Basket + Wand stored-InfiniDirt visibility PASS - 2026-12-26

- BuilderWandModel.planWithInfiniDirt added (pure funding reserved stored item, ordinary Dirt first, coins per remainder). BuilderWandInfiniDirtGameTest live PASS38s: crosshair actual EAST face of connected Dirt seed, stored InfiniDirt virtual, zero Dirt inventory/storage, purse2->0, extruded2 Dirt. Negative: synthetic different Dirt EAST request while crosshair different -> denied, purse unchanged2, no block placed. Log skyagent-wand-infinidirt-live.log.
- Hoe/Basket live PASS40s log skyagent-rowtools-live.log: Hoe test implementation tilled whole contiguous coarse-dirt row5 to farmland; farmland surface15/16 aim fixed. Fixed FarmingRowToolsModel sow to place crop at y+1 above farmland and check air above. Basket seeded5 real WHEAT age0, wheat seeds5->0. Original test implementations only.

### InfiniDirt Wand INSIDE Builder Ruler funding live PASS - 2026-12-26

- User correction: InfiniDirt Wand normally stored inside Builder Wand/Ruler, not only direct right-click. Added BuilderRulerModel.planPlacementWithInfiniDirt: ordinary Dirt inventory/storage first, remainder funded by InfiniDirt item stored in ruler at1 coin/block, InfiniDirt item not consumed, only Dirt eligible, purse limit. Unit test funded3 with0/0 inventory/storage purse5->2, mixed2 inv+1 storage+2 coins, no wand infini fails, soul sand rejected. Live BuilderRulerGameTest second support: ruler storage holds InfiniDirt test item (Dirt storage0), virtual purse3, TOP click facingEAST fills3 Dirt coins3->0, InfiniDirt remains stored. PASS41s log skyagent-ruler-infinidirt-live.log. Direct InfiniDirt right-click live test remains valid separate ability; integration now covered.

### LIVE InfiniDirt Wand test implementation PASS - 2026-12-26

- New InfiniDirtWandGameTest suite infinidirt: labeled stick InfiniDirt Wand, FLAT Stone support, no Dirt inventory, virtual purse5. Live TOP click placed one real minecraft:dirt at support above target; virtual purse5->4; item remained inventory; live crosshair/reach and normal swing. PASS36s log skyagent-infinidirt-live.log screenshot asset skyagent-infinidirt-wand-live.png. Original test implementation only not real Hypixel.

### LIVE Prismapump test implementation PASS - 2026-12-26

- New PrismapumpGameTest suite pumptest: labeled stick Prismapump, fixed FLAT solid support Stone at x3 feet -60, obstacle Stone at east+4. Live TOP click facing EAST, hand swing/reach check; server PrismapumpModel places3 real WATER source blocks east+1..+3 then stops before obstacle; Stone at east+4 untouched; item remains inventory. PASS36s log skyagent-pump-live.log screenshot asset skyagent-prismapump-water-line-live.png. Test double only not real Hypixel.

### LIVE Builder Ruler test implementation PASS - 2026-12-26

- New BuilderRulerGameTest suite rulertest exercises original server-side test item named Builder Ruler (labeled test double, not Hypixel): fixed FLAT Stone support, five Dirt inventory. Area Planner TOP-face live click facingEAST placed line x+1..+5, inventory5->0. Organised Builder sneak-right-click on first Dirt collected contiguous5 into ruler storage5 and line air. Area Planner again with inventory0 storage5 placed line5 storage5->0. Live crosshair/reach checks on every use; no teleport; PASS40s log skyagent-ruler-live.log screenshot asset skyagent-builder-ruler-line-live.png. Pure BuilderRulerModel semantics tested; live runtime still integrated inside gametest callback, not production module. Full suite184/776 green,26.4 compile.

### Nether Wart Pouch/Basket pure model research/tests - 2026-12-26

- Wiki facts: RARE storage tool, left-click storage54 stacks=3456 items, right-click Alchemist Bliss plants row of Nether Wart on soul sand, max250 per use, consumed; obstacle later does not refund non-sown crops. Added NetherWartPouchModel with explicit row assumptions, soil/obstacle/storage checks, cap250, store capacity. Tests cover300->250 cap remaining50, storage-limited4, capacity3456/store; obstacle stops after2 consuming only2, non-soul reject, row ends non-soul. Prismapump pure model committed. Runtime/live proper farm still pending; no real scan yet.

### Prismapump pure model research/tests - 2026-12-26

- Wiki facts: on solid block pumps water facing until obstruction/159 cells, needs support under source, direct activation since0.18 item remains inventory; opposite direction normal bucket flow not modelled. Added PrismapumpModel explicit adjacent-first-cell assumption; stops obstacle/unsupported gap; cap159. Tests cover supported line/gap/obstacle/unsupported first/cap159/non-solid reject. Pure model only.

### Hoe/Basket row tool pure model from wiki facts - 2026-12-26

- Researched official wiki: Hoe of Greatest Tilling EPIC tills whole row, applicable Dirt/Grass/Coarse Dirt/Podzol; Basket of Seeds EPIC Farmer Delight seeds row of farmland, max250 crops/use, consumes crops, obstacle later does not refund committed crops. Added FarmingRowToolsModel with explicit assumptions (horizontal cardinal row starting clicked block; till stops at first non-applicable; sow fills consecutive empty farmland up to250/supply, stops at obstacle; requested>250 capped reason). Tests cover coarse-dirt till stop stone, basket250 cap supply, obstacle stop consumption, non-farmland reject. Prismapump/Nether Wart Pouch/real runtime still pending; pure model only.

### Litematica reader validated on four genuine local schematics - 2026-12-26

- Real Litematica smoke exposed older/current field differences: Position/Size x,y,z lowercase; inverted selections negative Size components; fixed normalization (negative extends from corner: origin+=size+1, abs size). LitematicaRealFileSmokeTest reads genuine local 8gt sand duper (102 nonair), Pigman Nether (107547), Pigman Overworld (331? actually3131), wizardhouse inverted (9430). Real files now load; still no professional Garden SuperFarm scan received. InfiniDirt Wand pure model+tests also committed. Full suite green.

### InfiniDirt Wand pure model research/tests - 2026-12-26

- Researched official wiki: InfiniDirt Wand UNCOMMON right-click places Dirt costing1 coin/block, no dirt item consumed; can supply Dirt inside Builder Wand/Ruler still1 coin/block; only ordinary full solid supports (not farmland/water/glowstone/crops); old Apr2021 bug used both inventory and coins was fixed. Added InfiniDirtWandModel direct placement coin check/support/target and fundLine budgeting: ordinary inventory/storage Dirt first then coins for remainder; only Dirt; coin-limited prefix. Tests cover direct coin cost, insufficient coin, inventory-first budget, shortage, non-Dirt rejection. Pure model only, no live server item; full tests green.

### Whole-Garden schematic categorizer first pass + tests - 2026-12-26

- Added GardenSchematicAnalyzer.analyze(schematic, terrainFloorY): ignores ground <=floorY, finds farm-signature voxels (Soul Sand/farmland/crops/water/trapdoors/stairs/permanent blocks), groups horizontally 8-connected signature columns into separate farms, expands each region to non-terrain blocks in its XZ bounds and reports bounds, palette counts, per-Y layer counts and construction hints for water/soil/till stages. Pure analysis, no block placement. Synthetic test splits two separated farms, ignores terrain33 blocks, verifies farm A5 voxels/2 layers/water hint, farmB4/carrot palette, no-signature fail-closed. Not yet validated on real whole-Garden .litematic scan. Full tests green.

### LIVE operational single-plot wheat farm PASS (labeled tool doubles) - 2026-12-26

- OperationalFarmGameTest suite wheatfarm loads real one_plot_wheat_farm.schem:7x7x2,20 farmland[moisture=7],15 water[level=0],20 wheat[age=0],6 Stone water-retaining end caps;98 footprint cells. Access builds4 coarse-dirt seeds+6 caps; walking PathExecutor first (FlyToStand only fallback).16 NORTH wand-double fills complete4 coarse-dirt lanes, server verified after each lane. Why coarse dirt: plain Dirt above FLAT grass floor converted by random grass spread mid-run. Hoe test-double tills all20 farmland moisture7; Prismapump double fills15 contained water sources; Basket double sows20 wheat age0. All interactions live crosshair/reach checked; server verified whole98-cell footprint operational states; storage32->16; no teleport. PASS1m25s log skyagent-operational-wheat-gametest.log, screenshot assets/skyagent-one-plot-wheat-farm-operational.png. Full176 suites/760 tests green,26.4 compile. Custom compact single plot, tool doubles only, not official Farming Council design or real Hypixel/Swofty items.

### Operational farm plan derived from schematic palette - 2026-12-26

- Added OperationalFarmPlan.fromSchematic: extracts20 farmland,15 water,20 wheat cells from loaded one_plot_wheat_farm.schem; derives4 Dirt seed blocks at bed south ends and16 NORTH-face wand steps filling remaining bed cells; tool stage enum Hoe/Prismapump/Basket. No farm coordinates embedded in planner. OperationalFarmSchematicTest second test verifies lanes x5,7,9,11 seed z9,16 extrusions,3 tool stages. Not live-built yet; tool doubles still to wire.

### Operational one-plot farm schematic resource + loader test - 2026-12-26

- Added reproducible GZIP Sponge-v2 resource one_plot_wheat_farm.schem (7x5x2):20 farmland[moisture=7],15 water,20 wheat[age=0],55 targets; OperationalFarmSchematicTest validates. Full176 suites/759 tests green,26.4 compile. No Swofty Prismapump/Basket/Hoe/InfiniDirt entries found; tool doubles/vanilla operations pending. Not built live yet; custom compact single plot not official full tutorial.

### Live farm validated cell-by-cell against loaded Sponge .schem - 2026-12-26

- StructuralFarmGameTest now writes/loads real gzip Sponge-v2 farm schematic (33 targets), server-checks all45 cells of5x3x3 footprint against loaded map:27 Dirt+6 Stone, gaps air. PASS1m1s log skyagent-structural-farm-gametest.log; screenshot archived assets/skyagent-structural-farm-dry-prototype.png. Added bounded test-only repair for server-lagged predicted seed placements (not triggered in latest pass); production Access authoritative-oracle gap still open. Full175 suites/758 tests green,26.4 compile. Dry structural prototype/test-double only.

### LIVE compact dry structural farm PASS + Access avoids pending targets - 2026-12-26

- StructuralFarmGameTest (suite farmstructure) builds dry 5x3x3 prototype live in FLAT gametest with wand test double: Access builds 15-block seed (9 Dirt+6 Stone), normal-input flight to ground stand, 3 UP wand clicks layer y+1 each fill3 storage Dirt, Access builds two 2-high Stone observation pillars, flight to pillars and 3 more UP wand clicks layer y+2 fill3 each. Server final verifies27 Dirt (3 beds*3long*3tall)+6 Stone channels, channel gaps above Air, inventory Dirt0, storage32->14,6 uses*3 fills. Test PASS1m2s. Added BuildTickExecutor.Access.prepareForPlan; MinecraftBuildAccess excludes plan target cells from standing candidates preventing future-target stands (fixed no_viable_stand). Server settle wait120 ticks. Full175 suites/758 tests green,26.4 compile, old builderwand regression PASS. Dry structural prototype/test-double only; no water/tilling/crops/trapdoors/real wand validation.

### Structural farm blueprint + six-pass wand simulation tests - 2026-12-26

- Added StructuralFarmBlueprint.compactDryPrototype: 5x3x3 compact dry crop-bed module, 3 disconnected Dirt lanes (27 Dirt over3 layers) +2 Stone channels (6 Stone), no water/crops/trapdoors yet. Six UP wand passes (3 lanes x2 higher layers) expected3 fills each; unit simulation with storage32 consumes18 to14 and final world equals blueprint 33 blocks (Dirt+Stone only), channels untouched. Trusted GZIP Sponge-v2 .schem fixture loads to exactly33 blocks via SchematicLoader. Tests2; full175 suites/758 tests green,26.4 compile. Live gametest execution of this farm prototype still pending; not operational farm or real wand validation.

### Velocity-predicted flight controller + cyan flight target debug box - 2026-12-26

- Replaced low-speed forward/back pulse throttle with velocity-aware stopping math: observed along-heading velocity, online drag EMA, closed-form coast v*d/(1-d), projected stop error; hold FORWARD when short/HOLD BACK if overshoot/deadband release; descend distance<=0.24 and speed<0.03. Frozen absolute heading retained; gametest camera yawRange0 pitchRange0.515 over21 samples; flight DONE. BuildDebugRenderer publishes cyan box/ray/label FLY TO at FlyToStand target, clears DONE/cancel; gametest asserts target and captures screenshot asset. Full174 suites/756 tests,26.4 compile,gametest PASS. Full operational farm still pending active goal; official tutorial needs soul sand layers/trapdoors/water/tilling/crops; wand cannot place crops/water.

### FlyToStand camera stabilized + bot builds own scaffold - 2026-12-26

- Fixed camera twist: replaced per-tick point lookAt (re-resolved as player moved, yawRange539deg) with one absolute yaw/pitch heading; FORWARD ahead/BACK after overshoot with low speed cap; gametest camera samples after aligned yawRange0.000 pitchRange0.726 deg over37 samples. Bot-built scaffold: Access/Executor places Stone2 at4,-60,5 and4,-59,5 from ground, server verified, no fixture setBlock; reselect wand slot8 after scaffold. FlyToStand lands4,-58,5, third L layer storage32->25, descend DONE, Access fallback high target DONE; full174 suites/756 tests green,26.4 compile. Test-double/vanilla mayfly/Stone+Dirt fixture grants only.

### Flight fallback in MinecraftBuildAccess + schematic-seeded flat gametest PASS - 2026-12-26

- FLAT gametest now generates trusted Sponge-v2 .schem; SchematicLoader->BuildPlanner->MinecraftBuildAccess builds L seed. External 2-block stone fixture scaffold beside L lets normal-input mayfly FlyToStand (target4,-58,5) land centered outside target footprint; test double refuses player-overlap fills; third L layer extruded from storage32->25 visible only from high stand. FlyToStand hover clearance (startY+1.5) enables desc flight back to ground; tightened settle avoids landing drift. Access fallback live: PathExecutor no-path -> granted flight fallback to stand4,-58,5 -> landed -> placed Dirt target7,-57,5 -> server block/inventory verified, DONE1/1 IDLE. No tp/teleport in gametest; vanilla mayfly stand-in, not real soup; real wand incomplete not claimed. Full174 suites/756 tests green, jar/26.4/gametest compile pass.

### FlyToStand normal-input flight reaches L high stand; third matching layer extruded; no teleport - 2026-12-26

- Added bounded FlyToStand using only JUMP/Sneak/FORWARD/Sneak with server-granted mayfly read-only; double-tap takeoff, ascend, low-speed throttled horizontal, descend/land/verify; fail-closed key release. Integrated into MinecraftBuildAccess when PathExecutor to prevalidated elevated stand fails and mayfly true; post-landing ray/hit revalidation. FLAT gametest grants vanilla mayfly stand-in (not real soup): blind third story from ground denied; FlyToStand moved (5.56,-60,3.66)->(6.76,-58,5.57) target6,-58,5 via normal inputs; from high stand live crosshair sees UP and test-double wand extrudes third matching L layer y+2, storage32->25, missing corner air, no tp commands. HandSwing already present. Full174 suites/756 tests green,26.4 compile. Still test-double/vanilla-flight stand-in; Access flight fallback not separately live-exercised; schematic flow pending.

### FLAT Builder Wand L-surface gametest without teleport + visibility guard + flight research - 2026-12-26

- Corrected invalid draft test that used /tp to third story. New FLAT gametest uses natural flat spawn, no tp; real MinecraftBuildAccess builds 7-block connected L surface, test-double wand click only when actual crosshair/reach match extrudes matching L layer (missing corner stays air), inventory14->7->0; blind third-story attempt from ground denied (crosshair hits north side not UP), no y+2 blocks/storage change. HandSwing vanilla arm swing cross-version shim added for direct gameMode use. Added BuilderWandModel (>241 whole-use refusal, connected faces, storage cap3456), UndoSession (latest-only expiry caller TTL), SchematicLoader Sponge gzip NBT subset, unit tests; 174 suites/756 tests green, 26.4 compile green. Flight research: existing FlightPilot/TravelPlanner are AOTE/AOTV hops not continuous soup/cookie flight; local Swofty lacks soup effects; FlyToStand next. Test-double only, not real incomplete Swofty wand.

### Macro testing research + local Swofty Builder Wand is unfinished; gitignore fix tracks agent.build - 2026-12-26

- Local Swofty BUILDERS_WAND tooltip says ITEM IS NOT FINISHED, no built-in storage; ability hardcodes164, inventory-only, TODO undo, island only. Not valid current wand validation; reverted harness grant and removed incomplete probe. Fixed .gitignore build/ patterns that hid src/.../agent/build package/tests; tracked all via commit7ec217f. Researched Fabric ClientGameTests (default FLAT singleplayer world, real client/server, item/input/screenshot tests; repo already has runClientGameTest suites), Mineflayer mocked units/local-vanilla integration; Hypixel rules explicitly disallow gameplay automation/macros, so testing only local fixtures. Recommended BuilderWandGameTest flat-world test with clearly labeled test double for semantics; schematic NBT loader later. Full171/748 green.

### Farm schematic research + 5-row PASS / vertical 5-column fail-closed 3/5 - 2026-12-26

- Researched official Farming Council per-crop tutorials (no universal all-farm schematic) and mcbuild old two-part Timedeo pumpkin litematic; Builder Wand wiki 241 same-type connected faces, crops unsupported/buggy, undo last, Garden use unverified. Bot on local Swofty (Dirt proxy): 5-block ground row (9,100,11..15) fully PASS 5/5 real Dirt, Dirt16->11, stands7,7->6,10->6,12, IDLE held empty; vertical 5-column (12,100..104,13) built 3/5 real Dirt (counts16->13) from stands9,100,12 and11,101,12 then STOPPED no viable higher standing/reach for top faces, y103/y104 air, no false success. Improvements: flexible interior aim sampling, stand vertical search dy -4..+2, actionable executor exception reason. Still no live Builder Wand/Ruler/Garden/crops/water/tilling; full171 suites/748 tests/0 failures.

### General blueprint build Access + live L-shape at two Swofty locations PASS - 2026-12-26

- Added agent.build.MinecraftBuildAccess implementing BuildTickExecutor.Access for arbitrary nearby targets: pre-validated real standing blocks, normal PathExecutor Goal.oneOf navigation, actual-eye exposed support-face ray solve (UP/WEST live), smooth RotationManager aim, vanilla useItemOn, exact block + hotbar count decrease verification, then advanceWithoutStepping (next target re-plans). BuildTickExecutor gains optional advanceWithoutStepping default false preserving bridge contract; new unit test 2-target stay placement. Dev smoke startGeneralBlueprintForSmoke/ownership + driver smokeLocalGeneralLBuild/smokeLBuildChoice. Live placed dirt L at (9,100,12),(9,100,13),(10,100,12) and second location (9,100,11),(9,100,12),(10,100,11): 3/3 real blocks each, Dirt16->13, stands 7,9 ->6,11 ->7,10 and 7,8 ->6,10 ->7,9, IDLE held empty; full 171 suites/748 tests/0 failures/17 skipped. Still flat-ground small slice, no arbitrary terrain/schematic/Garden/wand/storage/rollback; no ban-proof claim.

### Task 114 - paid-test restart cap denial preserves committed artificial spend - 2026-12-25

- Fresh client on paid-test file runsToday1 spend0.25: explicit smoke enable+arm=true; tick1 allowed=false daily_run_cap armed=true; no gap/probe/routine, agentState IDLE runsToday1; file unchanged runsToday1 spentToday0.25 spentMonth0.25. Confirms restart denial before starter does not alter prior committed spend. Smoke-only artificial cost; no real AI/ledger/UI/timer/Garden/acceptance.

### Task 112 - live allowed scheduled run commits/persists artificial $0.25 estimate - 2026-12-25

- Added smokeLocalScheduledPaid plan estimated0.25 daily5 monthly10; live on separate schedule-gate-paid-test.json: tick1 allowed=true gate_committed_and_routine_started armed=false -> gap routine bridge15/15 cross9,100,32 COMPLETED actions5 ticks357; persisted runsToday1 spentToday0.25 spentMonth0.25. Complements Task106 denied low-cap wrote nothing. Artificial estimates only, not real AI pricing/SpendLedger; smoke programmatic/local; normal profile file untouched.

### Task 106 - live nonzero-cost daily budget cap denies scheduled start - 2026-12-25

- Added smoke-only schedule file override (skyagent.smokeScheduleFile only when skyagent.smoke true) and smokeLocalScheduledLowCap plan dailyCap0.10 estimated0.25. Live log arm=true; tick1 allowed=false reason=daily_budget_cap armed=true; DENIED agentState=IDLE runsToday=0; no gap/probe/routine; separate budget-test file not created (denial wrote nothing). Normal profile schedule file untouched. Smoke programmatic/hardcoded/local only; no real AI cost/SpendLedger/UI/timer/Garden/wand/economy/acceptance.

### Task 103 - live restart persisted daily cap denies second scheduled launch - 2026-12-25

- Driver now logs and ends smoke wait on scheduler denial. Fresh second client after Task102 persisted runsToday1: explicit enable+arm=true; tick1 allowed=false reason=daily_run_cap armed=true; no gap/probe/routine started, agentState IDLE runsToday1; persisted file remains runsToday1. Real process-restart persistence/gate fail-closed before starter verified. Smoke programmatic enable/arm/hardcoded plan/cost0 only; no normal timer/UI/real AI budget/ledger/Garden/acceptance.

### Task 102 - live smoke gated scheduler starts registered routine end-to-end - 2026-12-25

- Driver smokeLocalScheduledGap explicitly enables SkyAgentAddon.scheduleGate and arms GatedRoutineScheduler for local_gap_bridge_walk (smoke-only, UTC window, maxRuns1 $5/$10 cap, estimated0); ticks real scheduler against file-backed gate/store/starter AgentRoutineModule. Log explicit arm=true; tick1 allowed=true gate_committed_and_routine_started armed=false; gap detect -> bridge15/15 -> cross9,100,32 -> Jerry verified click -> COMPLETED actions5 ticks355. Persisted schedule-gate.json runsToday1 day2026-12-25 safetyStop false. Smoke programmatic enable/arm/hardcoded local only; no normal UI/timer/real ledger/AI cost/production routine/Garden/wand/acceptance.

### Task 101 - explicit one-shot gated routine scheduler consumer + tests - 2026-12-25

- Added GatedRoutineScheduler: explicit arm only, no self-arm/timer; tick evaluates gate, denial leaves armed/no counters/start; allowed tick commits and disarms before invoking Starter once; starter rejection/exception counted one attempted run, no retry; not-armed returns scheduler_not_armed. GatedRoutineSchedulerTest (2). Not wired to live module/tick/UI/real starter/SpendLedger; no actual scheduled live run; full 171 suites/747 tests/0 failures/17 skipped.

### Task 98 - schedule gate service instantiated at real config path - 2026-12-25

- SkyAgentAddon initializes ScheduleGateService(configDir/skyagent/schedule-gate.json) and exposes scheduleGate(); restored disabled, never auto-started; no timer/tick/UI/run consumer yet. Compiles/full tests green 170 suites/745 tests; no new live run.

### Task 97 - real F8 manual key starts registered local tree routine live - 2026-12-25

- Registered SkyAgent Local Tree Routine default F8 only under skyagent.smoke; SkyAgentModule F8 consumes, enables AgentRoutineModule, starts local_tree_harvest budget600/5.0. Added smokeLocalWaitF8 waiting driver mode incl settle gate. Real Windows F8 after retry consumed start=true; trunk logs y100..104 broken ticks133/70/70/70/106 -> outcome COMPLETED reason=tree_harvested_logs_5_oak_inventory_5_baseline_0 actions11 ticks525 IDLE. Smoke-only key/hardcoded local; no production UI/Garden/wand/AI/economy/acceptance.

### Task 96 - real F9 manual key start verified live end-to-end - 2026-12-25

- Added smokeLocalWaitF9 driver mode that waits without starting work. Real F9 keypress to focused local Minecraft window logged manual key F9 start=true (smoke local only), then gap detect -> bridge15/15 -> cross -> Jerry menu verified click -> routine COMPLETED reason=patch_notes_verified_and_closed actions5 ticks356. Driver afterward attempted extra helper interact; MinecraftMenuAccess failed closed no_container_screen_open, no click, IDLE held=''. Smoke-only key now live verified.

### Task 94 - file-backed schedule gate service facade - 2026-12-25

- Added ScheduleGateService(Path): loads store (always disabled), explicit enable/disable/latchSafety, evaluate, commitRunStart persists only allowed run, latch persists. ScheduleGateServiceTest shows committed counters/latch survive reload, require explicit enable again, denied not persisted. Not wired to actual config/module timer/UI/real ledger/live run; full 170 suites/745 tests/0 failures/17 skipped.

### Task 93 - persistent schedule counter store pure core - 2026-12-25

- Added ScheduleGateController.Snapshot/restoreDisabled (always disabled on restore, valid nonneg finite counters; preserves safety latch/day/month/spend). Added ScheduleGateStore local atomic JSON with LocalDate/YearMonth adapters; missing/corrupt/invalid -> disabled zero controller; null save false. ScheduleGateStoreTest (2). Not wired to real config/journal/timer/UI/SpendLedger/live schedule; full 169 suites/744 tests/0 failures/17 skipped.

### Task 92 - stateful schedule gate controller/counters pure core - 2026-12-25

- Added in-memory ScheduleGateController: default disabled, enable/disable, latchSafety disables+blocks; evaluate uses GatedScheduler with day/month counters; commitRunStart increments runs/spend only if allowed, denials change nothing; day rollover resets daily but keeps monthly, month rollover resets monthly. ScheduleGateControllerTest (2). No timer/tick/disk persistence/real ledger/UI/live scheduled run; full 168 suites/742 tests/0 failures/17 skipped.

### Task 90 - tree routine 3/3 COMPLETED after 60-tick island-settle gate - 2026-12-25

- Diagnosed Task89 third-run timeout race: Swofty island CREATE completed ~2s after probe started on preloaded client terrain. Driver LOCAL_ROUTINE_TREE now waits 60 extra ready ticks before enabling/starting. Three fresh sequential runs all COMPLETED local_tree_harvest actions11 ticks525; inventory baseline0 -> oakLogs 7/5/5 for five broken logs (runs2/3 exact; run1 extra2 unexplained, only verify increase). Smoke local stability hardening only; no general tree/Garden/wand/acceptance.

### Task 89 - repeated local tree routine runs 2 COMPLETED, 1 fail-closed - 2026-12-25

- Driver now waits for RoutineSession terminal instead of first intermediate SkyAgent IDLE during tree routine; ran three fresh sequential local tree routines exit0. Runs1/2 COMPLETED reason tree_harvested_logs_5_oak_inventory_5_baseline_0 actions11 ticks530/529. Run3 first log remained Oak Log through 160 ATTACK ticks -> probe TIMEOUT -> routine STOPPED safety:ROUTINE_FAILED local log probe timeout actions1 ticks161 held=''. Cause undiagnosed; honest 2/3 only, timeout fails closed; do not claim stable tree 3/3.

### Task 88 - registered local tree harvest routine COMPLETED live - 2026-12-25

- Added smoke-only LocalTreeHarvestRoutine (ID local_tree_harvest, GOAL gap_walk_local_tree_4_100_10) registered in AgentRoutineModule under smoke. Manual start: breaks observed Oak Logs y100..104 via smooth aim/ATTACK, walks normal PathExecutor to trunk base for drops, waits pickup, verifies IDLE/target/no held/inventory increase. Live outcome COMPLETED reason=tree_harvested_logs_5_oak_inventory_5_baseline_0 actions=11 ticks=533. Hardcoded local oak column/dev routine only; no ToolSelector/XP/leaves cleanup/general tree discovery/Garden/wand/acceptance.

### Task 87 - local tree harvest -> PathExecutor pickup -> oak logs in inventory - 2026-12-25

- After five real oak logs broken, driver started normal PathExecutor to trunk base (4,100,10); pickup walk logs tick10 coords6,100,8 oakLogs=0 -> tick20 coords4,100,10 oakLogs=8; settled coords4,100,10 oakLogs=8 held='' IDLE. Real drop pickup/inventory increase; five explicitly broken vs 8 inventory not reconciled (possible branch/server drops, audit open). Dev probe only, no workflow/routine/Garden/acceptance.

### Task 86 - local oak trunk 5 logs broken sequentially live (dev primitive) - 2026-12-25

- Dev log probe continues up observed Oak Log trunk column (4,100..104,10): each smooth aim onTarget + real ATTACK; all 5 blocks observed Air, ticks139 first then 70/70/106; final IDLE targetAir=true held=''. Multi-log tree primitive only: no drop/inventory/XP/tool/workflow/routine integration, hardcoded dev target; no Garden/onboarding acceptance.

### Task 85 - first real local tree-foraging log break PASS (dev primitive) - 2026-12-25

- Added dev-only startLocalLogProbeForSmoke/tick: smooth RotationManager lookAt oak log (4,100,10), onTarget gate, real InputKey.ATTACK hold; log remains Oak Log then observed Air at139 ticks; complete IDLE and releaseAll held=''. Log task85. Tree primitive only: no drop/inventory verification, no ToolSelector/TreeHarvestWorkflow integration, no routine registration; full 167 suites/740 tests/0 failures/17 skipped.

### Task 83 - latest-code registered local routine regression PASS - 2026-12-25

- Fresh dev client exit0 on latest code: gap fallback bridge DONE15/15 -> crossing complete9,100,32 -> Jerry interact entity286 -> verified selector slot11 -> outcome COMPLETED actions5 ticks357. Local smoke regression only, not acceptance0/3; confirms exact target block id selection did not regress dirt bridge'### Task 82 - gated scheduler pure gate core + tests - 2026-12-25

- Added agent.scheduler.GatedScheduler: requires explicit user enable, no safety stop, private/Garden context, active local-time window incl overnight, daily run cap, daily/monthly estimated cost caps; manual start still required on pass; invalid/missing fail closed. GatedSchedulerTest (2). No actual schedule/timer/ledger/UI wiring yet; full 167 suites/740 tests/0 failures/17 skipped.

### Task 81 - generalized build Access honors target block id exactly - 2026-12-25

- MinecraftBridgeAccess BuildTickExecutor overload prepareBlock(ordinal,target) now requires exact known-safe hotbar item id == target.blockId(), no silent fallback; legacy bridge prepareBlock(int) remains any-safe for auto fallback. Compiles/full 166 suites/738 tests pass; not separately live re-run; still straight-bridge-specialized geometry/standing.

### Task 80 - automatic gap fallback uses generalized BuildTickExecutor live - 2026-12-25

- SkyAgentModule auto gap builder switched from BridgeTickExecutor to BuildTickExecutor over BuildPlanner targets; MinecraftBridgeAccess Access overloads used. Live registered routine manual session: gap detect7,99,16 count15 -> bridge DONE15/15 -> crossing complete9,100,32 -> Jerry menu selector allowed slot11 -> outcome COMPLETED reason=patch_notes_verified_and_closed actions5 ticks357. Still specialized straight bridge Access/dev routine; full 166 suites/738 tests/0 failures/17 skipped.

### Task 79 - generalized BuildTickExecutor live 15-target local build PASS - 2026-12-25

- MinecraftBridgeAccess implements BuildTickExecutor.Access overloads; driver bridge probe now uses generalized BuildTickExecutor over BuildPlanner targets instead of BridgeTickExecutor. Live local Swofty built 15/15 Dirt (counts 16->1), DONE reason=build_completed_and_verified coords7,100,30, then PathExecutor crossed to9,100,32 IDLE held=''. Still straight-bridge specialized Minecraft Access; no arbitrary schematic/Garden/wand/ruler/storage, no acceptance; full 166 suites/738 tests/0 failures/17 skipped.

### Task 78 - generalized blueprint tick executor core - 2026-12-25

- Added agent.build.BuildTickExecutor over BuildPlanner ordered targets with generic Access: align, prepare, geometry, aim/place, observed block presence before step, observed standing before next target, bounded waits/fail-closed release, DONE terminal. BuildTickExecutorTest (3). Still pure generalized core; real Minecraft Access/schematic/Garden/wand execution not wired; full 166 suites/738 tests/0 failures/17 skipped.

### Task 77 - Builder Wand/Ruler capability/mode policy pure core - 2026-12-25

- Added agent.build.BuildingToolPolicy exact title+ability lore identification for Builder Wand/Ruler and conservative modeFor: right-click build modes allowed; Ruler collect (sneak-right-click) and storage (left-click) only when collectionAndStorageApproved true (default false); unknown/near-match tools NONE. BuildingToolPolicyTest (2). No live lore/storage/use/wand execution yet; full 165 suites/735 tests/0 failures/17 skipped.

### Task 76 - smoke-local F9 manual routine key entry - 2026-12-25

- Registered SkyAgent Local Smoke Routine F9 only under skyagent.smoke; SkyAgentModule consumes click, enables AgentRoutineModule, manually starts LocalGapBridgeWalkRoutine via public ID/GOAL constants. Compiles; F9 not physically tested; no normal key/production routine/acceptance change.

### Task 74 - three consecutive local routine sessions COMPLETED (local stability only) - 2026-12-25

- Ran 3 consecutive fresh dev-client local Swofty sessions manually starting smoke LocalGapBridgeWalkRoutine (not KEEP_OPEN). All exit0; each gap detect -> bridge15/15 -> cross9,100,32 -> Jerry interact -> selector allowed slot11 Patch Notes -> close verified; outcomes COMPLETED reason=patch_notes_verified_and_closed actions=5 ticks355/357/357. Logs task74-run1/2/3. Still smoke local demo/hardcoded coords/no AI/chat/user-present fresh Hypixel profile: NOT formal onboarding acceptance (0/3).

### Task 73 - registered routine owns full local gap bridge cross Jerry PatchNotes verified close - 2026-12-25

- Extended smoke-only LocalGapBridgeWalkRoutine phases after arrival: MinecraftNpcAccess.interactNearest Jerry -> wait Jerry Assistant -> MinecraftMenuAccess click verified PatchNotes -> wait Patch Notes -> close -> verify closed/IDLE/target/no held. Live outcome COMPLETED reason=patch_notes_verified_and_closed actions=5 ticks=353. Added MinecraftNpcAccess bounded target interaction. Still dev-only hardcoded local Swofty chain, not general onboarding fresh-profile acceptance 0/3; no Garden/wand/live AI/economy.

### Task 72 - registered AgentRoutineModule manual local gap walk routine PASS - 2026-12-25

- Registered AgentRoutineModule in ModuleRegistry under skyagent.smoke; added dev-only LocalGapBridgeWalkRoutine (manual start only) delegating to SkyAgentModule auto gap fallback and verifying IDLE/target/no held inputs. Live log started=true Running local_gap_bridge_walk -> bridge15/15 -> crossed9,100,32 -> outcome state=COMPLETED actions=1 ticks=349. RoutineModule onOutcome logs outcome. Dev-only, not general onboarding/Garden/wand; acceptance 0/3.

### Task 71 - production MinecraftMenuAccess adapter drives verified click live - 2026-12-25

- Added agent.menu.MinecraftMenuAccess.clickVerifiedSlot: requires ContainerScreen, reads real title+nonempty hover names, MenuActionSelector gate, sends vanilla PICKUP only if allowed. Driver now calls adapter; full auto gap->15 bridge->cross->Jerry chain logs selector allowed=true then Patch Notes screen and clean close IDLE. Still dev helper timing/interact not OnboardingRoutine/acceptance.

### Task 70 - verified MenuActionSelector live gates real click + tests - 2026-12-25

- Added agent.menu.MenuActionSelector pure exact-title/expected-slot/unique-item guard with color stripping and fail-closed reasons; MenuActionSelectorTest (2). Driver builds real title+item map from observed menu and clicks only when allowed; live full gap->bridge->cross->Jerry chain logs selector allowed=true slot=11 reason=verified_menu_title_item_and_unique_slot then Patch Notes screen and clean close. Full 164 suites/733 tests/0 failures/17 skipped. Still dev helper click not OnboardingRoutine/acceptance.

### Task 68 - full auto gap detect -> 15 bridge -> cross -> Jerry Assistant -> Patch Notes -> close PASS (dev demo) - 2026-12-25

- Driver flag autoGapDetect now continues after module auto walk arrival into dev helper Jerry interact/slot11 Patch Notes click/close. Live local Swofty chain all steps passed; still helper-triggered UI, scoped module gap fallback, not real OnboardingRoutine/acceptance.

### Task 67 - automatic terrain gap detection -> bridge -> cross target PASS - 2026-12-25

- SkyAgentModule.startAutoGapBridgeWalkForSmoke(target) scans real level along dominant cardinal axis, ignores non-solid plants, finds contiguous missing-floor gap 1..24, then automatic edge approach/bridge/cross. Live local Swofty detected firstTarget7,99,16 count15 step+Z, placed 15/15, crossed to 9,100,32 IDLE held=''. Scoped dev fallback; no general arbitrary route/garden/wand/onboarding acceptance yet.

### Task 66 - module-owned automatic gap fallback walk PASS - 2026-12-25

- SkyAgentModule.startAutoGapBridgeWalkForSmoke orchestrates normal PathExecutor to edge -> automatic 15-block bridge (BridgeTickExecutor/MinecraftBridgeAccess) -> retry/cross target. Live local Swofty log: edge reached, bridge DONE 15/15, crossing complete target reached 9,100,32 IDLE held=''. Fixed ordinal0 alignment direction (sneak forward initial overhang, BACK stable camera later). Scoped dev helper not general global PathExecutor unreachable auto-detection/Garden/wand yet.

### Task 65 - verified real Jerry menu click opens Patch Notes GUI - 2026-12-25

- Dev probe after bridge+cross opens Jerry Assistant; clicks verified slot11 Patch Notes via handleContainerInput PICKUP; observed ContainerScreen title Patch Notes and changed menu items; closed IDLE held=''. Safe only; helper click not production onboarding adapter/acceptance.

### Task 64 - bridge -> cross -> original far Jerry GUI PASS (dev demo) - 2026-12-25

- Local harness Jerry restored original far-platform 33.5; driver after normal PathExecutor crossing interacts dev helper and opens Jerry The Assistant (ChestMenu 72/38 nonEmpty), closes IDLE held=''. Full chain bridge 15/15 -> PathExecutor cross -> Jerry menu observed. Still helper-triggered/dev only, not OnboardingRoutine/acceptance.

### Task 62 - agent-built bridge crossed by normal PathExecutor PASS - 2026-12-25

- Dev driver after 15/15 shift bridge starts module.startWalkToForSmoke((9,100,32)); live log crossing ticks camera yaw/pitch smooth from back-down to far platform, held BACK/RIGHT, ends IDLE held='' at coords9,100,32. Proves newly placed bridge is real navigable terrain. Still driver-triggered, not automatic gap fallback/general Garden build; onboarding 0/3.

### Task 61 - stable-camera shift-style full bridge PASS - 2026-12-25

- Reworked MinecraftBridgeAccess backpedal: after aim keep back-facing camera, sneak+BACK one tick to next overhang via alignForPlacement; requestStep BACK, standing releases BACK. Slide face hit point laterally to player eye column within face bounds so yaw stays bridge-axis and no drift. Live local Swofty: 15/15 Dirt placed z16..30, counts 16->1, held BACK+SNEAK during run, final DONE held SNEAK. Screenshot archived. Dev probe only; no PathExecutor fallback/general build/Garden/wand yet.

### Task 59 - full 15-block local void bridge PASS + hotbar double-count fix - 2026-12-25

- Fixed MinecraftBridgeAccess hotspot double-subtracting consumed Dirt (live count vs used counter); removed used-count gate. Live dev probe placed 15/15 Dirt across local Swofty void at z16..30, count 16->1, every block target air->present and ray/smooth-camera/vanilla useItemOn verified, final DONE held SNEAK then released. Current camera is overhang forward (turn back to aim, forward to next edge); proper shift-bridging stable backpedal view is next refactor. Logs/evidence docs; still dev only, no PathExecutor fallback/general Garden/wand/storage.

### Task 58 - two-block bridge loop + direction-aware overhang alignment - 2026-12-25

- Added multi-block target advancement and alignForPlacement (bounded timeout); fixed backward sneaking via smooth RotationManager look toward bridge direction. Live local Swofty: 2/2 dirt placed at z16,z17, count 16->15->14, ray/target verification per block, DONE held SNEAK. Dev loop only; no PathExecutor fallback/general build executor/wand/storage yet.

### Round 58 — honest completion audit (not complete) — 2026-12-25

- Recorded remaining-gates audit in docs/verification: local pure cores + one-block smooth bridge/real movement/Jerry menu verified, but onboarding 0/3, Garden/tree-foraging proof, general build/wand/ruler/PathExecutor fallback, live AI/economy/gated scheduling remain incomplete. No goal completion claim.

### Task 57 — genuine one-block placement verified with inventory consumption — 2026-12-25

- `MinecraftBridgeAccess.blockPresent` requires target cell appear and selected hotbar item count decrease; logs before/after. Live smooth RotationManager-gated overhang probe: target air `(7,99,16)` appeared, `item=minecraft:dirt countBefore=16 countAfter=15`, `DONE placed=1/1 bridge_completed_and_verified`. Genuine dev one-block proof; no multi-block/PathExecutor fallback/Garden/wand yet.

### Task 56 — live debug ghost overlay screenshot — 2026-12-25

- Dev bridge probe captures screenshot while ghost RUNNING; live green 3D ghost box/beam/text visible over void target during smooth-camera placement; then probe reached DONE placed=1/1 at `(7,99,16)`. Text scale oversized; HUD painting/toggle/face-normal still pending. Screenshot/log archived in Task56 evidence.

### Task 55 — Fabric world-space ghost overlay renderer — 2026-12-25

- Added `agent.build.BuildDebugRenderer` using existing Render3D.blockBox/line/text, hooked from Kelpie tick before Render3D.snapshotTick; bridge dev probe publishes dirt target ghost each tick with phase/reason. Compiles/full tests pass; no live overlay screenshot/HUD painting/toggle yet.

### Task 54 — pure build debug ghost/HUD snapshot model — 2026-12-25

- Added `agent.build.BuildDebugModel`: per-target ghost states/colors, next valid target highlight, HUD lines with total/completed/rejected/overlay/phase/reason and explicit ghosts-are-not-real warning. `BuildDebugModelTest` (2). No actual world renderer/HUD/toggle yet.

### Task 53 — smooth RotationManager-gated real placement probe — 2026-12-25

- `MinecraftBridgeAccess` no longer direct-sets yaw/pitch: `RotationManager.lookAt(...PRIORITY_AIM,25f)`; placement deferred until `isOnTarget(2f)`, then real `useItemOn(BlockHitResult)`. Target-cell verification fixed to planned air target (not existing support), standing requires target block present/tighter tolerance; ray clip inward epsilon fixes boundary miss. Live local overhang probe: waiting_for_observed_block several ticks → DONE placed=1/1 at `(7,99,16)` after ray matched SOUTH face `(7,99,15)`. Dev one-block only; no PathExecutor fallback/Garden/wand/debug overlay yet.

### Task 50 — overhang bridge solver probe still fail-closed — 2026-12-25

- Fixed-target `MinecraftBridgeAccess` for planned support; dev probe aligns via SNEAK overhang (z~16.18), solver rejects `no_exposed_support_face_in_reach_or_line_of_sight`, placed 0/1 held=''. Added solver rejection log. Still no real agent block placement; instrument actual ClipContext hit/direction next. Task43 earlier claim stands corrected.

### Task 49 — bridge live-test correction: no genuine new block placed yet — 2026-12-25

- Solver-backed `MinecraftBridgeAccess` correctly rejected the prior target `(7,99,15)` because it is already solid grass; exact-block Goal walked player to feet z15 (`7,100,15`), next support target `(7,99,16)` is void and adjacent SOUTH side face from above is occluded by the top face of support block z15. Live probe stopped `missing_placement_geometry_0`, placed=0/1, held=''. **Correction: Task 43 one-block "PASS" was a false positive**—old adapter only checked `!isAir` on pre-existing grass and stepped onto existing ground; no dirt was actually consumed/placed. Real bridging remains unverified; needs valid placement geometry (e.g. top-face/support candidate) and inventory-consumption verification.

### Task 48 — generalized build planner core + solver-backed bridge access — 2026-12-25

- Added `agent.build.BuildPlanner`: general blueprint Target, duplicate/limit validation, deterministic layer→bottom-up→x→z ordering, per-block demand and missing-from-inventory calculation; `BuildPlannerTest` (2).
- Wired `MinecraftBridgeAccess` to `BridgePlacementSolver` with real ClientLevel block-state/AABB/ClipContext probe and vanilla `MultiPlayerGameMode.useItemOn(BlockHitResult)`; direct aim from solved hit point. Compiles/full tests pass; live solver-backed placement not yet run. Test UI roughness accepted for now; cleaner UI later.

### Task 46 — placement-face solver core + local background-mode flag — 2026-12-25

- Added `agent.movement.BridgePlacementSolver`: enumerate six support faces, exact face-centre hit points, replaceable target/entity collision check, reach<=8 and clear-ray probe; nearest valid face/fallback; `BridgePlacementSolverTest` (3).
- Added default-off `AgentConfig.localBackgroundMode`; when explicitly enabled in isolated `.mcprofile` it skips focus-loss automation stop only; options `pauseOnLostFocus:false` set locally. Not proven with actual unfocused tab-out yet; default safety unchanged. Adapter still uses direct face aim, solver not wired to real hit result/click yet.

### Task 43 — real local one-block bridge placement probe PASS — 2026-12-25

- Added `agent.movement.MinecraftBridgeAccess`: real hotbar allowlist select/equip, `BridgeGeometry` face aim, `InputManager.rightClick` one placement, real `ClientLevel` block-state presence check, short FORWARD step, real position standing verification and FORWARD release on confirmed standing. Dev-only `smokeLocalBridgeOneBlock` probe walks via normal PathExecutor to island edge then drives one-block `BridgeTickExecutor` plan.
- Local Swofty harness-only survival hotbar Dirt×16 on first spawn. Live log/screenshot: path arrived IDLE at `7,100,14`, probe progressed waiting block → waiting standing coords `7,100,15` → `DONE placed=1/1 bridge_completed_and_verified`; real dirt placed at edge. Not PathExecutor fallback/live 15-block bridge yet; direct aim/dev probe only.

### Task 42 — bridge hotbar inventory source policy pure core — 2026-12-25

- Added `agent.movement.BridgeInventoryPolicy`: slots 0–8 only; conservative known-safe full-cube non-gravity non-hazard allowlist; requires gap+reserve usable blocks; unknown/unsafe/slab/tool excluded. `BridgeInventoryPolicyTest` (2). No real hotbar read/equip/chest/place/PathExecutor fallback yet.

### Task 41 — tick-driven bridge place/observe/step executor core — 2026-12-25

- Added `agent.movement.BridgeTickExecutor`: non-blocking tick protocol prepare→aim→requestPlace→observed blockPresent→only then requestStep→observed standingOn→count; bounded waits, timeout/missing/exception fail closed releaseAll/latch; DONE/STOPPED terminal. `BridgeTickExecutorTest` (3). No real Minecraft Access/PathExecutor fallback/live block yet.

### Task 40 — bridge aim/step geometry pure core — 2026-12-25

- Added `agent.movement.BridgeGeometry`: cardinal next support block, exposed side-face aim point, Minecraft yaw/pitch (positive down), next-block-center step destination; invalid steps/eye height rejected. `BridgeGeometryTest` (2). No game Access/PathExecutor fallback/live placement yet.

### Task 39 — bridge place-verify-step executor pure state machine — 2026-12-25

- Added `agent.movement.BridgeExecutor`: only BridgePlanner BRIDGE starts; strict prepare→place+observe→only if APPEARED step+observe→only if STANDING increment; missing block/placement/step/hazard fail closed with releaseAll and permanent STOPPED; DONE terminal/no repeat. `BridgeExecutorTest` (4). No game Access adapter/PathExecutor fallback/live block yet.

### Task 38 — smart bridge safety planner pure core — 2026-12-25

- Added `agent.movement.BridgePlanner` + `Policy.defaultSafe`: straight cardinal same-level gap scan, fluids/hazards/unknown/off-level/blocked clearance fail closed, private/Garden only, max gap 24, reserve 1, requires real available solid blocks ≥ gap+reserve; NO_BRIDGE for walkable ground, BRIDGE with exact required count, or STOP reason. `BridgePlannerTest` (4).
- No PathExecutor fallback/executor placement/inventory selection/live bridge yet; planner only cannot place or acquire blocks.

### Task 37 — local Jerry reached and assistant menu observed — 2026-12-25

- Local harness-only relocation of Swofty Jerry to reachable spawn island `(9.5,100,12.5)` (rebuilt local loader/image); dev probe target updated. Real PathExecutor walked from `7,100,7` to ~`8.34,100,11.41`, arrived IDLE/held='' in ~1s; dev helper interacted with Villager id118 and observed ContainerScreen `Jerry The Assistant`, ChestMenu 72 slots/37 nonEmpty incl Patch Notes/Deliveries/Visits and Guesting/Close, closed without clicking any item. Docs/screenshot archived; still helper menu probe, not onboarding acceptance.

### Task 36 — local Jerry route diagnosis: disconnected Swofty island geometry — 2026-12-25

- Dev-only terrain diagnostic in `AgentSmokeDriver`: full x/z top-block map plus wide gap scan (x -64..64, y60..110, z15..31) logged in Jerry probe. Found only platform edges at z15 and z31 (count=13); no bridge/launch pad between spawn and Jerry platform. PathExecutor fail-closed was correct, not a routing bug. No agent bypass/teleport used.

### Task 35 — local SkyBlock Jerry PathExecutor probe (safe unreachable stop) — 2026-12-25

- Added dev-only `SkyAgentModule.startWalkToForSmoke(BlockPos)` using normal PathExecutor/controller/journal; `smokeLocalJerryProbe` driver attempts real agent walk to local Swofty Jerry default `(9,100,32)`, then (only on arrival) nearby-entity interact/menu slot logging/close; no Move Jerry click/chat.
- Live local probe stopped fail-closed `no path: goal unreachable in the loaded area`, state STOPPED, held=''; no menu reached. Documented local Swofty Jerry chest-GUI difference vs synthetic onboarding dialogue and next staged-waypoint work.

### Task 23b — first real SkyAgent movement and panic stop on local Swofty SkyBlock island — 2026-12-25

- Extended dev-only smoke helper: local trial waits for island loading screen to finish and `y>=90` before enabling module; added `smokeLocalSkyblockTrial` and `smokeKeepOpen`; fixed complete log to state agent-module state/helper usage. Local Swofty harness patched generic null-skin reads and rebuilt loader/image.
- Live local evidence: real agent debug walk on Your Island had HandLook yaw/pitch progression, held FORWARD/SPRINT, arrived after 14 ticks and released; second walk panic path stopped STOPPED with held='' and safety logs; screenshots/log archived. Still smoke debug-walk, not onboarding acceptance.

### Task 23 local Swofty recon helper — 2026-12-25

- Dev-only `AgentSmokeDriver` flags `smokeObserve`/`smokeEnterSkyBlock`/`smokeKeepOpen` (off by default): observe-only log/screenshots; local-harness glide + one NPC interact to enter Swofty Prototype Lobby SkyBlock; stay-open visible window. Fixed complete log to not claim zero actions when helper used.
- Local WSL Swofty 26.2 stack built/run and real local Your Island reached; see `docs/verification/2026-12-25-skyagent-task23-local-swofty-recon.md` (harness patches not in SkyAgent repo). No agent routine action/acceptance claimed.

### Task 28 — budget enforcer, trade planner, execution guard, direct-trade approval core — 2026-12-25

- Added `agent.economy.BudgetEnforcer`, `TradePlanner`, `ExecutionGuard`, `DirectTradeApproval`: Balanced reserve/purchase/daily/loss/bad-fill gates, two-source valuation-gated Bazaar flip with explicit routes/timestamp/fees/margin, sell-existing plan, exact confirm-screen field guard, explicit user-only pending direct-trade/gift approvals. `TradeGuardTest` (4). No live feed/GUI/execution.

### Task 27 (partial) — price book, fee model and conservative valuation — 2026-12-25

- Added `agent.economy.PriceBook`, `FeeModel`, `Valuation`: two-source freshness/disagreement/volume consensus with conservative bid/ask, configurable placeholder fees, after-tax margin gates; `EconomyValuationTest` (3). No live market API/feed or research service yet.

### Tasks 23–24 — onboarding recon prep + pure state machine — 2026-12-25

- Added `docs/runbooks/onboarding-recon.md`, explicit synthetic-unverified `src/test/resources/agent/onboarding/fresh_profile_sequence.json`, pure `agent.routines.onboarding.OnboardingRoutine` observed-state machine (no hardcoded coords/chat; verified option allowlist; wrong scope/unknown screen/entity/player/safety/timeout stops), and `OnboardingRoutineTest` (3).
- No live fresh-profile recon, real Minecraft observers/action execution or registration; Task25 first-slice not accepted. Added prepared `docs/runbooks/first-live-trial.md` and `docs/verification/first-slice.md` (0/3 runs).

### Task 21b — live SafetyCoordinator actuator wiring + smoke — 2026-12-25

- Added `SkyAgentAddon.safety` / `SafetyCoordinator` game actuator; `SkyAgentModule.emergencyStop` now trips atomic `StopProtocol`, cancels owned walk/routines, releases all inputs, resets rotations, blocks controller into STOPPED (`StopCode.SAFETY_GATE` added), alerts/logs and journals incident/end via SessionJournal. Explicit re-enable resets latch. Chat pending hook is no-op (no live sender).
- Live local flat-world smoke verified real PANIC_KEY actuator path/logs and journal seq17–24; archived under `docs/verification/skyagent-task21b-safety-live/`. Still no live detector feed/sound/screenshot/chat cancellation.

### Task 22 — offline adversarial scenario suite — 2026-12-25

- Added `OfflineAdversarialScenarioTest` (6) covering close watcher/Hub false positive/check-like chat/unexpected GUI/teleport/death stops, price swap/stale/missing/disagreement deferral, missing axe/low mana/Soulflow/unlicensed capability/disabled ability, cap/malformed/timeout Jev, 30-day mood/budget month boundary, corrupt journal/playbook recovery/invalidation.
- Added `PriceConsensus` helper (safe agreement/stale/missing/disagreement).

### Task 21 — safety detectors + fail-closed stop protocol pure core — 2026-12-25

- Added `agent.safety.CheckDetector`, `WorldChangeDetector`, `PlayerObservationDetector`, `FailsafeRegistry`, `AlertService`, `StopProtocol`: priority local signals, private/Garden sustained close-watcher only, world baseline/change, atomic latch before cleanup, exception-isolated cancel/release/keep-open/block/alert/journal steps, idempotent already-tripped, explicit user reset only.
- Added `SafetyProtocolTest` (5). No live detector feed or game actuator wiring yet; Task22 offline scenarios next.

### Task 20 — DeepSeek chat orchestrator/style/trigger/validator core — 2026-12-25

- Added `agent.ai.chat.PersonaConfig`, `ChatTriggerPolicy`, `ReplyValidator`, `ChatStyleLearner`, `ChatOrchestrator`: local trigger/cooldown/rate/quiet/suspicion preemption, direct accusation STOP_ALERT, aggregate-only style summary, sanitized prompt-injection context, strict short-plain reply validation, mocked DeepSeek orchestration with stop-cancelled pending replies and no send on failure/missing key.
- Added `ChatOrchestratorTest` (5). No real chat listener/sender, live DeepSeek call or keys smoke yet.

### Task 19 — Jev judgment policy/gate + synthetic calibration core — 2026-12-25

- Added `agent.ai.judgment.JudgmentPolicy`, `JevGate`: local-first short-circuit, pinned jev-1.16.0 atomic YES/NO questions, sanitized bounded state request + payload hash, asymmetric high-confidence SAFE/STOP vs low-confidence/malformed/timeout/error UNKNOWN-blocking, no raw state in result.
- Added `JevGateTest` (5) with held-out synthetic 12-case calibration metrics. No live Jev call or real context/tick integration yet.

### Task 18 — async AI transport, typed clients, pricing and spend ledger (mock core) — 2026-12-25

- Added `agent.ai.AiException`, `AiTransport` (JDK HttpClient bounded daemon executor/timeouts/no redirects/response cap/one retry for 429 or idempotent 5xx), `PricingTable`, atomic combined-provider `SpendLedger` (preflight cap/record actual/month rollover/corrupt fail-closed), `JevClient` (pinned jev-1.16.0, typed parse, cache), `DeepSeekClient` (fixed endpoint, short max tokens/no tools).
- Added `AiTransportTest` (3), `AiClientsAndLedgerTest` (4). No live API call made; orchestrator/UI scheduling and live pricing/header verification remain.

### Task 17 — durable parameterized playbooks + local trace optimizer core — 2026-12-25

- Added `agent.memory.Playbook`, `PlaybookStore`, `agent.planner.PlaybookOptimizer`: validated schema-v1 parameterized playbook with world/profile/tool fingerprints and metrics/stop conditions, atomic local save/load/delete with corrupt/unsupported rejection, reuse validation reasons; local verified-trace optimizer keeps best run only when improved, safetyStops override, deterministic replay, repeated underperformance discard suggestion and bounded alternative/journal summary.
- Added `PlaybookStoreTest` (4), `PlaybookOptimizerTest` (4). No live exporter/routine replay or SessionJournal write yet.

### Task 16 — ToolSelector + tree-harvest workflow policy core — 2026-12-25

- Added `agent.knowledge.ToolStats`, `agent.movement.ToolSelector`, `agent.workflow.TreeHarvestWorkflow`: verified-axe logs/sec ranking, unverified fallback/stop, safe/aim/range gating, Foraging-only Throwing Axe eligibility with explicit 20-tick cooldown and no Park Enthusiast bonus, Hub/no-throw, lore-change/fallback baseline swing, verified harvest/finish and tree-disappeared/full/unsafe stops.
- Added `ToolSelectorTest` (2), `TreeHarvestWorkflowTest` (4). No live inventory/lore/InputManager routine execution or recorder yet.

### Task 15 — local TaskCompiler + coverage-route synthesizer pure core — 2026-12-25

- Added `agent.planner.GatherResourceActivity`, `GatherTreeResourceActivity`, `TaskCompiler` and `agent.world.RoutePlan`, `CoverageRouteSynthesizer`: verified tree template mapping (unknown rejected), deterministic beam width32 route selection over safe TreeResources with travel/service/budget/target/max stops, replan after vanished nodes, regrowth retry, unsafe exclusion, explanation and naive-nearest comparison.
- Added `TaskCompilerTest` (3), `CoverageRouteSynthesizerTest` (4). No live routine/PathExecutor consumption or measured tick costs yet.

### Task 14 — surveyor/resource map/tree grouper pure core — 2026-12-25

- Added `agent.world.ResourceNode`, `SurveyBudget`, `ResourceMap`, `Surveyor`, `TreeGrouper`: observed-only nodes, nearest-first budgeted chunk snapshot polling with pause/resume/no-rescan, client patch, chunk unload and WorldScope fingerprint invalidation, safe target filters; connected log grouping with trunk/work positions, tiny-pile/hazard/contested/inaccessible flags and deterministic TreeResource output.
- Added `SurveyorTest` (5), `TreeGrouperTest` (2). No live BlockScanner/chunk adapter or path consumer yet.

### Task 13 — owned routine contract/registry/session/module shell — 2026-12-25

- Added `agent.routines.Routine`, `ActionDecision`, `TaskContext`, `RoutineRegistry`, `RoutineSession`, default-off `AgentRoutineModule`: verified allow-list, precondition/step/verify/finish/fail/stop, bounded action budget, one active routine, stop/world-change cleanup, no step after terminal, terminal outcome listener/journal action.
- Added `RoutineSessionTest` (6). No real routine registered/implemented yet; no manual key/HUD/AgentController rescan integration yet.

### Task 12 — mood/curiosity daily planner + activity envelope pure core — 2026-12-25

- Added `agent.planner.DriveModel`, `MoodSampler`, `UtilityScorer`, `ActivityEnvelope`, `SessionPlan`, `DailyPlanner`: seeded bounded mood/drift, transparent utility (drives × risk/feasibility × novelty/diminishing outcome × energy/priority), top-3 weighted choice, optional small secondary, fatigue/failure-shortened varied breaks/micro-pauses, readable why/success/stop and explicit user-start/no-unattended flags.
- Added `MoodSamplerTest` (3) and `DailyPlannerTest` (5), including 30-day varied feasible simulation. No persistence/live starter integration yet.

### Task 11 — progression requirements + upgrade planner pure core — 2026-12-25

- Added `agent.progression.Requirement`, `ProgressState`, `UpgradeCandidate`, `GapAnalyzer`, `CollectionPlan`, `AcquisitionPlan`, `UpgradePlanner`: pure requirement gaps, Balanced caps (reserve/per-purchase/daily deployment), seven outcomes, stepping-stone and veto/priority ranking, stale/missing price DEFER, evidence/confidence reasons.
- Added `UpgradePlannerTest` (7). No ItemKnowledge catalogue or journal wiring yet; no network/model involved.

### Task 10 — passive ProfileSnapshot + safe MenuScanner core — 2026-12-25

- Added `ProfileSnapshot` (`Observed<T>`, item/slot/screen/coords records), `AccountReadings`, pure `AccountScanner` with conservative UNKNOWN handling and structural profile classification, and `agent.world.MenuScanner` allow-list read-only probe state machine (paused + private island/garden only, title/tick/slot checks, UNKNOWN_STOP + shouldClose).
- Added `AccountScannerTest` (4) and `MenuScannerTest` (3). Live Kelpie adapter, owned menu open/read/close routine and clean-profile live inspection are not wired yet.

### Task 10b — live passive reader + bounded menu probe routine core — 2026-12-25

- Added `GameAccountReader` reading local server/area/island/coords/health/purse/hotbar/inventory/sidebar/mana via Kelpie/Minecraft readers; unavailable fields stay UNKNOWN. Dev smoke now logs one passive account summary.
- Added `MenuProbeRoutine` owned bounded open-read-close state machine over abstract `Access` with 20-tick close wait and `MenuScanner` validation, plus `MenuProbeRoutineTest` (4). No game Access implementation yet; actual menu probing not live-wired.
- Live local flat-world smoke: classification UNKNOWN, real server/coords/health/hotbar/inventory observed, mana/equipment/pet/tab UNKNOWN; full suite 621 tests green.

### Task 9 — append-only journal + profile continuity — 2026-12-25

- Added `agent.memory.EventCodec`, `JournalStore`, `Compactor`, `ProfileState`, `SessionRecord`, `GoalMemory`: checksummed schema-v1 JSONL events, secret/player-key redaction, legacy-v0 migration, crash/corrupt-tail recovery with preserved backup, atomic daily journals/profile/snapshot compaction, last-N query.
- Added `JournalStoreTest` (6): append/replay/restart, corrupt tail, checksum tamper, Asia/Singapore boundaries/idempotent compaction, secret scan, v0 migration. No production game caller yet; future path `.mcprofile/config/skyagent/memory/`.

### Task 9b — live session journal wiring — 2026-12-25

- Added `SessionJournal` facade and initialized it from `SkyAgentAddon` at `<configDir>/skyagent/memory` using configured timezone (failure null-safe).
- `SkyAgentModule` now records enable/session start, debug-walk goal/action/arrival, emergency-stop safety incident + session end + compaction, and module-disable end.
- Added `SessionJournalTest` (3). Live local flat-world smoke wrote 8 checksummed events and compacted `profile.json`, `journals/2026-12-25.{json,txt}`, `snapshots/latest.json`; archived under `docs/verification/skyagent-task9b-memory-live/`. Budget/playbook live producers still pending.

### Task 8 — capability registry / resource model / bridge (pure core) — 2026-12-25

- Added bundled `assets/skyagent/movement_capabilities.json` (12 abilities; high-risk/new default disabled) with `CapabilityRegistry` validation, `ResourceModel` health/mana/Soulflow/cooldown checks and `CapabilityBridge` checks + filtering of exact existing `TravelAbility.of(TeleportItem)` implementations.
- Added `CapabilityBridgeTest` (7). No live inventory adapter or PathExecutor/TeleportPlanner call site yet; default behaviour unchanged. `TravelAbility.of` is now public for the bridge.

### Task 8b — live observation adapter + execution gates — 2026-12-25

- Added `LiveCapabilityProbe` (pure Source→Observation sanitisation, conservative unknown resources, safe world scope) and `GameCapabilityProbe` (reads hotbar `TeleportItem.find()` lore parse, live mana/health, Hypixel/AreaRules, config overrides).
- Wired `PathExecutor.startHop` AOTE instant / AOTV Etherwarp checks and `tickFlight` instant check through `GameCapabilityProbe`; existing TravelPlanner/FlightPilot logic unchanged. AOTV Etherwarp stays high-risk default-disabled.
- Added `LiveCapabilityProbeTest` (3). Full suite 129 suites / 601 tests green. No live Hypixel SkyBlock test was possible; Swofty remains 26.3-incompatible.

### Task 7 — opt-in walking HandLook + camera trace — 2026-12-25

- Added `agent.rotation.HandLook` target planner: rest/dead-zone hysteresis and bounded corner anticipation lead around the existing `WalkSteer` look-ahead direction.
- `PathExecutor.look` now uses `Easing.HAND` for non-precise walking only when `AgentConfig.handLookEnabled` is true (or explicit `handLook(true)` override). Precise jump/water aim, flight aim, exact `humanize(false)` and the default `HumanLook` path are unchanged. Keys still come from `WalkSteer` with actual player yaw.
- Added `HandLookTest` (4) and deterministic `HandLookCameraTraceTest` (2); documented modes/tuning/limits in `docs/CAMERA.md`. Default stays off until reviewed.
- Dev smoke driver logs `handLookConfig` and actual `yaw/pitch` for the first 30 debug-walk ticks (gated by `-Dskyagent.smoke=true`, logging only). Live local A/B on flat world passed: both modes reached IDLE in 13 ticks; baseline immediate flick vs HandLook 5-tick reaction/gradual settle; default kept HumanLook/off after review.

### Task 6 — Easing.HAND / HandLook manager integration — 2026-12-25

- Added `RotationRequest.Easing.HAND` and pure tick adapter `agent.rotation.HandTurn`; RotationManager keeps per-owner hand sessions across per-tick request replacement and clears them on world reset. Existing SMOOTH/LINEAR/TRACK paths unchanged.
- HAND emits whole mouse counts as the server-visible tick rotation, feeds actual deltas into the existing `Turn.between` view seam, preserves yaw continuity across ±180, and honours request speed via an optional `HandMouseModel` speed ceiling.
- Added `AgentConfig.handLookEnabled` default `false`; no automatic caller uses HAND yet (PathExecutor A/B adoption is Task 7).
- Added 7 pure tests (HandTurnTest 4, RotationRequestHandTest 3); existing Turn/HAND model/config tests pass.

### Task 5 — pure HandMouseModel — 2026-12-25

- Added `agent.rotation.HandMath`, `HandProfile`, `HandMouseModel`: per-session seeded hand, natural minimum-jerk strokes, Fitts-like timing, overshoot/corrections, lift-split wide turns, reaction latency, mid-stroke re-aim, bounded idle drift, whole mouse-count quantisation with residual carry and a no-overshoot precise mode.
- Not wired into RotationManager/PathExecutor yet (Task 6/7); default game behaviour is unchanged.
- Added 16 pure tests (`HandMouseModelTest` 12, `HandMathTest` 4).

### Task 4 — clean dev profile + live smoke driver — 2026-12-25

- Added Loom `runDirectory = file("../../.mcprofile")` so dev runs use the isolated project profile, never `%APPDATA%\.minecraft`.
- Added `AgentSmokeDriver` (only active with `-Dskyagent.smoke=true`): local programmatic connect, fresh-profile onboarding skip, enable shell, screenshot via Minecraft, debug walk, emergency-stop path, graceful stop. Added Gradle `-Psmoke`/`-PsmokeJoin` wiring.
- Added WSL helper scripts for fetching/preparing the private Swofty test server and local-only ports/offline proxy; no secrets in repo.
- Live smoke passed on a local flat 26.2 world: IDLE HUD, debug walk RUNNING with held FORWARD/SPRINT, arrival IDLE with inputs released, second walk stopped via PANIC_KEY with no held inputs. No API calls.

### Task 2 — SkyAgent control shell — 2026-12-25

- Added pure `agent.core.AgentController` state machine (`OFF/IDLE/SCANNING/PLANNING/RUNNING/PAUSED_NEEDS_USER/STOPPED`) with terminal, idempotent `StopReason` recording and clock-driven transition timestamps. Only `RUNNING` permits actuation.
- Registered `SkyAgentModule` (default off, never restored on launch) with a status HUD showing state, activity, held inputs, last stop, AI availability and cloud budget.
- Added an unbound-by-default singleplayer debug walk through Kelpie's `PathExecutor`; it is a smoke action, not a routine, and never starts automatically.
- Added `SkyAgentAddon` wiring: F10 default panic key in Controls, F10 handling inside screens, focus-loss stop while active, disconnect stop while active, and hard-stop cleanup that cancels owned walks/rotations, disables other controlling Kelpie modules and releases all synthetic inputs.
- Extended `KeybindManager` with an extra-key registration overload that accepts a default vanilla key code (used only for the F10 panic key). Existing keys remain unbound by default.
- Added English labels for the SkyAgent toggle, panic key and debug walk key.

### Task 3 — Agent config, secrets, redaction — 2026-12-25

- Added `AgentConfig` + `AgentConfigStore`: JSON at the game config directory `skyagent/config.json` (`.mcprofile/config/skyagent/config.json` in the clean profile). Defaults include US$5/month cloud cap, Asia/Singapore, Jev `jev-1.16.0`, DeepSeek `deepseek-flash`, and the Balanced economy caps. Invalid/corrupt files fall back to defaults with a HUD warning and are not overwritten.
- Added `SecretProvider`: reads `DEEPSEEK_API_KEY` and `TYPESAFE_API_KEY` from the environment only; exposes presence/availability booleans to the HUD, never key values.
- Added `SecretRedactor` + `RedactingLogger`: redact known secrets, Bearer/Authorization headers, `sk-`/`apikey_` shapes, token query parameters and Discord webhook URLs before any log sink.
- `SkyAgentAddon.init` now loads config and secret presence; the HUD shows AI readiness and the configured budget cap. No cloud API request is made by the shell.

### Tests added — 2026-12-25

- `AgentControllerTest` (8): full transition/validity matrix, pause/resume, stop from every state, idempotent first-reason retention, timestamps, reset.
- `AgentConfigTest` (6): defaults, missing-file create/reload, custom round-trip, corrupt JSON fallback without overwrite, invalid values rejection/fallback, empty file.
- `SecretProviderTest` (4): environment lookup/presence, missing/blank keys => local mode, config toggles, summary carries no key values.
- `SecretRedactorTest` (4): known/pattern redaction, harmless text/null, logger sink has no fake secrets, double-redaction stability.

### Fork baseline — 2026-12-25

- Imported Kelpie at `ad4cf970dd7f0faa3bc3fafad3099d801b46eed8`; source initially byte-identical to the audited snapshot.
- Added `UPSTREAM.md`, `CHANGES.md` and this fork notice in `README.md`.
- Extended `.gitignore` for local SkyAgent configuration, logs and the isolated `.mcprofile` game directory.
- No Java source behaviour changed yet.

### Planned (not implemented)

- `agent` layer: owned routines, account scanner, journal/memory, mood and upgrade planner.
- `HandLook` camera extension over Kelpie's `RotationManager`/`PathExecutor` seams.
- Surveyor, local Task Compiler, coverage routes and durable playbooks for dynamic tasks such as tree foraging.
- Jev/DeepSeek leaves with ledger, conservative gates and fail-closed stops.
- Economy automation with Balanced caps and direct-trade approval.
- Host scheduler, unlocked only after supervised soak gates.
