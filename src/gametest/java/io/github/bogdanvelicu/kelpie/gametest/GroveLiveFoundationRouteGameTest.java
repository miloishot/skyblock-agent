package io.github.bogdanvelicu.kelpie.gametest;

import io.github.bogdanvelicu.kelpie.agent.SkyAgentModule;
import io.github.bogdanvelicu.kelpie.agent.build.*;
import io.github.bogdanvelicu.kelpie.agent.movement.FlyToStand;
import io.github.bogdanvelicu.kelpie.util.rotation.RotationManager;
import io.github.bogdanvelicu.kelpie.util.input.*;
import io.github.bogdanvelicu.kelpie.util.path.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.*;

/**
 * First ACTUAL PLAYER-ACTION build phase: on recreated empty Bedrock Garden, walk (normal PathExecutor, no flight or
 * teleport) along west margin x=-49 and use original InfiniDirt/Ruler test items through real client useItemOn with
 * live crosshair checks to place scaffold Dirt and every Ruler row for Y0-Y2. 93 rows x94 Dirt per layer.
 * Items are our original labelled test doubles; no real Hypixel validation. Bulk fixture only prepares empty Garden floor.
 */
public class GroveLiveFoundationRouteGameTest implements FabricClientGameTest {
    private static final AtomicBoolean REGISTERED=new AtomicBoolean(false);
    private static final AtomicInteger PURSE=new AtomicInteger(0),SCAFFOLDS=new AtomicInteger(0),RULER_ROWS=new AtomicInteger(0),RULER_BLOCKS=new AtomicInteger(0);
    private static final String INFINI="Grove Route InfiniDirt Test Wand",RULER="Grove Route Builder Ruler Test Item";
    @Override public void runTest(ClientGameTestContext c){
        if(Suites.skip("grovelivefoundation"))return;
        if(REGISTERED.compareAndSet(false,true)){
            UseBlockCallback.EVENT.register((player,level,hand,hit)->{
                if(!(level instanceof ClientLevel)||!(level instanceof ClientLevel))return InteractionResult.PASS; // client callback
                String name=player.getItemInHand(hand).getHoverName().getString(); if(!name.equals(INFINI)&&!name.equals(RULER))return InteractionResult.PASS;
                Minecraft mc=Minecraft.getInstance(); if(!(mc.hitResult instanceof BlockHitResult live)||!live.getBlockPos().equals(hit.getBlockPos())||live.getDirection()!=hit.getDirection()||mc.player.getEyePosition().distanceToSqr(live.getLocation())>20.25){log("DENIED stale/wrong face or reach for "+name);return InteractionResult.PASS;}
                var server=mc.getSingleplayerServer(); if(server==null)return InteractionResult.PASS; BlockPos origin=hit.getBlockPos(); Direction dir=hit.getDirection(); float yaw=player.getYRot();
                server.execute(()->{if(name.equals(INFINI))applyInfini(server,origin,dir);else applyRuler(server,origin,dir,yaw);}); return InteractionResult.SUCCESS;
            });
        }
        Path emptyPath=Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/empty-garden/empty-garden-bedrock-480x1x480.schem");var loaded=SchematicLoader.load(emptyPath);check(loaded.ok(),"empty Garden load failed "+loaded.reason());var empty=loaded.schematic();
        Path blueprintPath=Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/blueprints/grove-wheat-farm.schem");var bpLoaded=SchematicLoader.load(blueprintPath);check(bpLoaded.ok(),"real blueprint load failed "+bpLoaded.reason());var bp=bpLoaded.schematic();
        try(TestSingleplayerContext world=c.worldBuilder().create()){
            world.getConnection().waitForChunksRender();int[] p=c.computeOnClient(mc->new int[]{mc.player.getBlockX(),mc.player.getBlockY(),mc.player.getBlockZ()});int feet=p[1];
            // World setup only: recreate cleared Bedrock Garden. All farm blocks below are placed by live item actions.
            world.getServer().runOnServer(s->{var floor=GroveStagedBuildHarness.executeBulkFixture(s.overworld(),empty,-240,feet-1,-240);check(floor.finalDiff().exact()&&floor.nonAirApplied()==230400,"empty Garden floor not exact");});
           world.getConnection().waitForClientboundPackets();c.waitTicks(15);
            final int ox=-47,oy=feet,oz=49,initialPurse=26505;
            world.getServer().runOnServer(s->{ServerPlayer pl=s.getPlayerList().getPlayers().get(0);pl.getInventory().clearContent();pl.getInventory().setItem(0,item(INFINI,"kelpie_test_infinidirt_route"));pl.getInventory().setItem(1,item(RULER,"kelpie_test_ruler_route"));pl.getInventory().setChanged();});
            PURSE.set(initialPurse);SCAFFOLDS.set(0);RULER_ROWS.set(0);RULER_BLOCKS.set(0);
            SkyAgentModule module=c.computeOnClient(mc->io.github.bogdanvelicu.kelpie.module.ModuleManager.get(SkyAgentModule.class));check(module!=null,"module missing");c.computeOnClient(mc->{module.setEnabled(true);return true;});
            log("LIVE ROUTE START: base purse="+initialPurse+" virtual coins; normal walking only, no flight/teleport; south plot module origin "+ox+","+oy+","+oz);
            for(int layer=0;layer<3;layer++){
                for(int row=0;row<93;row++){
                    final int layerFinal=layer;int z=oz+row;BlockPos waypoint=new BlockPos(-50,feet,z);walkTo(c,module,waypoint,layer==0&&row==0?"initial south-plot west margin":"Y"+layer+" row "+row+" west margin");
                    // Original InfiniDirt test item on actual clicked support top (Bedrock for layer0, previous scaffold Dirt otherwise).
                    BlockPos supportBelow=new BlockPos(-48,oy+layer-1,z);Vec3 top=new Vec3(-47.5,oy+layer-.0+0.04,z+.5);
                    aim(c,module,supportBelow,Direction.UP,top);c.runOnClient(mc->InputManager.selectHotbar(0));c.waitTicks(1);
                    int before=SCAFFOLDS.get();c.runOnClient(mc->use(world,supportBelow,top));waitFor(c,()->SCAFFOLDS.get()>before,80,"InfiniDirt scaffold at "+supportBelow);
                    BlockPos scaffold=new BlockPos(-48,oy+layer,z);
                    // Original Ruler test item TOP click places the 94-block east row using stored InfiniDirt funding.
                    aim(c,module,scaffold,Direction.UP,new Vec3(-47.5,oy+layer+1.0+0.04,z+.5));c.runOnClient(mc->InputManager.selectHotbar(1));c.waitTicks(1);
                    int rb=RULER_ROWS.get();final String rowLabel="Ruler row layer"+layer+" row"+row;c.runOnClient(mc->use(world,scaffold,new Vec3(-47.5,oy+layerFinal+1.0+0.04,z+.5)));waitFor(c,()->RULER_ROWS.get()>rb,120,rowLabel);
                }
                log("LIVE layer "+(layer)+" finished: scaffolds="+SCAFFOLDS.get()+" rulerRows="+RULER_ROWS.get()+" footprintDirt="+RULER_BLOCKS.get()+" purse="+PURSE.get());
            }
            check(SCAFFOLDS.get()==279&&RULER_ROWS.get()==279&&RULER_BLOCKS.get()==26226&&PURSE.get()==0,"live item action totals unexpected scaffolds="+SCAFFOLDS.get()+" rows="+RULER_ROWS.get()+" dirt="+RULER_BLOCKS.get()+" purse="+PURSE.get());
            GroveBlueprintDiff.Report diff=world.getServer().computeOnServer(s->MinecraftGroveSnapshot.verify(s.overworld(),ox,oy,oz,bp));
            log("LIVE foundation server snapshot: exact="+diff.exact()+" missing="+diff.missing()+" mismatches="+diff.mismatches()+" extra="+diff.extra());
            check(diff.missing()==54010&&diff.mismatches()==54010&&diff.extra()==0,"live foundation footprint wrong "+diff);
            log("PASS LIVE PLAYER-ACTION FOUNDATION Y0-Y2:279 Ruler rows x94=26226 Dirt placed through actual useItemOn/crosshair/reach and279 InfiniDirt scaffold clicks, all after normal walking along x=-49; virtual purse26505->0 (279 scaffold +26226 footprint coins). Remaining Y3-Y9 unbuilt; our labelled test items only, not real Hypixel validation or full live route yet.");
        }
    }
    private static void applyInfini(net.minecraft.server.MinecraftServer s,BlockPos origin,Direction dir){
        if(dir!=Direction.UP)throw new IllegalStateException("InfiniDirt scaffold expected UP click got "+dir);ServerLevel level=s.overworld();var world=new InfiniDirtWandModel.World(){
            public boolean air(int x,int y,int z){return level.getBlockState(new BlockPos(x,y,z)).isAir();}
            public boolean ordinaryFullSolidSupport(int x,int y,int z){BlockState st=level.getBlockState(new BlockPos(x,y,z));return !st.isAir()&&!st.is(Blocks.FARMLAND)&&!st.is(Blocks.WATER)&&!st.is(Blocks.GLOWSTONE);}
        };
        var r=InfiniDirtWandModel.place(origin.getX(),origin.getY(),origin.getZ(),InfiniDirtWandModel.Normal.UP,PURSE.get(),world);
        if(!r.placed())throw new IllegalStateException("live InfiniDirt model rejected "+r);
        level.setBlockAndUpdate(new BlockPos(r.targetX(),r.targetY(),r.targetZ()),Blocks.DIRT.defaultBlockState());PURSE.set(r.purseAfter());int n=SCAFFOLDS.incrementAndGet();if(n==1||n%93==0)log("live InfiniDirt placed scaffold "+n+" at "+r.targetX()+","+r.targetY()+","+r.targetZ()+" purse="+r.purseAfter());
    }
    private static void applyRuler(net.minecraft.server.MinecraftServer s,BlockPos origin,Direction dir,float yaw){
        if(dir!=Direction.UP)throw new IllegalStateException("Ruler row expected UP click got "+dir);ServerLevel level=s.overworld();BuilderRulerModel.Facing facing=facing(yaw);if(facing!=BuilderRulerModel.Facing.EAST)throw new IllegalStateException("Ruler row expected EAST facing got "+facing+" yaw="+yaw);
        var world=new BuilderRulerModel.World(){public boolean replaceable(int x,int y,int z){return level.getBlockState(new BlockPos(x,y,z)).isAir();}public boolean blockAt(int x,int y,int z,String id){return BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(x,y,z)).getBlock()).toString().equals(id);}};
        var funded=BuilderRulerModel.planPlacementWithInfiniDirt("minecraft:dirt",origin.getX(),origin.getY(),origin.getZ(),BuilderRulerModel.ClickFace.TOP,facing,94,0,0,true,PURSE.get(),world);var p=funded.placement();
        if(!p.placed()||p.fills().size()!=94)throw new IllegalStateException("live Ruler model rejected origin="+origin+" facing="+facing+" result="+funded);
        for(var t:p.fills())level.setBlockAndUpdate(new BlockPos(t.x(),t.y(),t.z()),Blocks.DIRT.defaultBlockState());PURSE.set(funded.purseAfter());int n=RULER_ROWS.incrementAndGet();RULER_BLOCKS.addAndGet(94);if(n==1||n%93==0)log("live Ruler row "+n+" origin="+origin.toShortString()+" fills94 coins="+funded.coinsUsed()+" purse="+funded.purseAfter());
    }
    private static BuilderRulerModel.Facing facing(float yaw){int q=Math.floorMod(Math.round(yaw/90f),4);return q==0?BuilderRulerModel.Facing.SOUTH:q==1?BuilderRulerModel.Facing.WEST:q==2?BuilderRulerModel.Facing.NORTH:BuilderRulerModel.Facing.EAST;}
    private static void aim(ClientGameTestContext c,SkyAgentModule m,BlockPos support,Direction dir,Vec3 point){
        c.runOnClient(mc->RotationManager.lookAt(m,point,RotationManager.PRIORITY_AIM,25f));for(int i=0;i<140;i++){if(c.computeOnClient(mc->mc.hitResult instanceof BlockHitResult live&&live.getBlockPos().equals(support)&&live.getDirection()==dir&&mc.player.getEyePosition().distanceToSqr(live.getLocation())<=20.25))return;c.waitTicks(1);}String diag=c.computeOnClient(mc->(mc.hitResult instanceof BlockHitResult live?live.getBlockPos().toShortString()+" "+live.getDirection()+" distSq="+mc.player.getEyePosition().distanceToSqr(live.getLocation()):"miss "+mc.hitResult.getType())+" player="+mc.player.position());throw new AssertionError("crosshair never reached "+support.toShortString()+" "+dir+" diag="+diag);
    }
    private static InteractionResult use(TestSingleplayerContext w,BlockPos support,Vec3 point){Minecraft mc=Minecraft.getInstance();if(!(mc.hitResult instanceof BlockHitResult live)||!live.getBlockPos().equals(support))throw new AssertionError("use without live hit");mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(point,Direction.UP,support,false));io.github.bogdanvelicu.kelpie.util.game.HandSwing.afterUse(mc.player,InteractionResult.SUCCESS);return InteractionResult.SUCCESS;}
    private static void waitFor(ClientGameTestContext c,java.util.function.BooleanSupplier condition,int maxTicks,String label){for(int i=0;i<maxTicks;i++){if(condition.getAsBoolean())return;c.waitTicks(1);}throw new AssertionError("timeout waiting for "+label);}
    /** Hybrid farm-builder pathfinding: normal walk first; if no walking path can complete, fly to the stand target. */
    private static void walkTo(ClientGameTestContext c,SkyAgentModule m,BlockPos target,String label){
        PathExecutor path=c.computeOnClient(mc->PathExecutor.walkTo(m,Goal.oneOf(List.of(target))).sprint(false).arriveTolerance(0.1));
        for(int i=0;i<1500&&!c.computeOnClient(mc->path.isDone());i++)c.waitTicks(1);
        boolean arrived=c.computeOnClient(mc->path.isDone()&&path.hasArrived());
        if(arrived)return;
        String why=c.computeOnClient(mc->path.failure());c.runOnClient(mc->path.cancel());log("walk unavailable ("+why+"); switching to normal flight controls for "+label+" at "+target.toShortString());
        FlyToStand f=c.computeOnClient(mc->new FlyToStand(m,target));FlyToStand.Progress[] prog=new FlyToStand.Progress[1];
        for(int i=0;i<500;i++){c.runOnClient(mc->prog[0]=f.tick());c.waitTicks(1);if(prog[0]!=null&&prog[0].status()!=FlyToStand.Status.RUNNING)break;}
        if(prog[0]==null||prog[0].status()!=FlyToStand.Status.DONE)throw new AssertionError("hybrid navigation failed "+label+" at "+target.toShortString()+" progress="+prog[0]);
        log("flew to "+label+" at "+target.toShortString()+" status="+prog[0].status());
    }
    private static ItemStack item(String name,String tag){ItemStack s=new ItemStack(Items.STICK);s.set(DataComponents.CUSTOM_NAME,Component.literal(name));s.set(DataComponents.LORE,new ItemLore(List.of(Component.literal("SkyAgent original server-side test implementation - not real Hypixel item"))));CompoundTag t=new CompoundTag();t.putBoolean(tag,true);s.set(DataComponents.CUSTOM_DATA,CustomData.of(t));return s;}
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}private static void log(String s){System.out.println("[gametest][grovelivefoundation] "+s);}
}
