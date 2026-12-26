package io.github.bogdanvelicu.kelpie.gametest;

import io.github.bogdanvelicu.kelpie.agent.SkyAgentModule;
import io.github.bogdanvelicu.kelpie.agent.build.BuilderRulerModel;
import io.github.bogdanvelicu.kelpie.util.input.InputKey;
import io.github.bogdanvelicu.kelpie.util.input.InputManager;
import io.github.bogdanvelicu.kelpie.util.rotation.RotationManager;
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
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import java.util.*;
import java.util.concurrent.atomic.*;

/** FLAT live test of our original server-side Builder's Ruler test implementation (not a Hypixel item). */
public class BuilderRulerGameTest implements FabricClientGameTest {
    private static final AtomicBoolean REGISTERED=new AtomicBoolean(false);
    private static volatile List<BuilderRulerModel.Target> lastFills=List.of();
    private static volatile BuilderRulerModel.Collected lastCollect=null;
    private static volatile String lastReason="none";
    private static final AtomicInteger stored=new AtomicInteger(0);
    private static final AtomicBoolean infiniInRuler=new AtomicBoolean(false);
    private static final AtomicInteger purse=new AtomicInteger(0);
    private static volatile int lastCoinsUsed=0;
    @Override public void runTest(ClientGameTestContext c){
        if(Suites.skip("rulertest")) return;
        if(REGISTERED.compareAndSet(false,true)) UseBlockCallback.EVENT.register((player,level,hand,hit)->{
            if(!(level instanceof ClientLevel)||!player.getItemInHand(hand).getHoverName().getString().equals("Builder's Ruler")) return InteractionResult.PASS;
            Minecraft mc=Minecraft.getInstance();
            if(!(mc.hitResult instanceof BlockHitResult live)||!live.getBlockPos().equals(hit.getBlockPos())||live.getDirection()!=hit.getDirection()||mc.player.getEyePosition().distanceToSqr(live.getLocation())>20.25){log("ruler DENIED stale face/reach");return InteractionResult.PASS;}
            var server=mc.getSingleplayerServer(); if(server==null) return InteractionResult.PASS;
            boolean collecting=player.isCrouching(); BlockPos origin=hit.getBlockPos(); Direction dir=hit.getDirection(); float yaw=player.getYRot();
            server.execute(()->apply(server,collecting,origin,dir,yaw)); return InteractionResult.SUCCESS;
        });
        try(TestSingleplayerContext world=c.worldBuilder().create()){
            world.getConnection().waitForChunksRender();
            int[] b=c.computeOnClient(mc->new int[]{mc.player.getBlockX(),mc.player.getBlockY(),mc.player.getBlockZ()}); int bx=b[0],feet=b[1],bz=b[2],sx=bx+3,sz=bz+1;
            world.getServer().runCommand("fill "+(bx-2)+" "+feet+" "+(bz-2)+" "+(bx+14)+" "+(feet+5)+" "+(bz+8)+" minecraft:air");
            world.getServer().runOnServer(s->{
                ServerPlayer p=s.getPlayerList().getPlayers().get(0); p.getInventory().clearContent(); p.getInventory().setItem(0,new ItemStack(Items.DIRT,5)); p.getInventory().setItem(8,ruler());
                s.overworld().setBlockAndUpdate(new BlockPos(sx,feet,sz),Blocks.STONE.defaultBlockState()); p.getInventory().setChanged();
            });
            world.getConnection().waitForClientboundPackets(); c.waitTicks(25); stored.set(0); infiniInRuler.set(false); purse.set(0); lastFills=List.of(); lastCollect=null; lastReason="none"; lastCoinsUsed=0;
            SkyAgentModule module=c.computeOnClient(mc->io.github.bogdanvelicu.kelpie.module.ModuleManager.get(SkyAgentModule.class)); check(module!=null,"module missing"); c.computeOnClient(mc->{module.setEnabled(true);return true;});
            log("fixed FLAT support at "+sx+","+feet+","+sz+"; Dirt5 inventory, empty ruler storage");
            BlockPos support=new BlockPos(sx,feet,sz); aim(c,module,support,Direction.UP,new Vec3(sx+.5,feet+1.04,sz+.5));
            c.runOnClient(mc->InputManager.selectHotbar(8)); c.waitTicks(2);
            c.runOnClient(mc->{mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(new Vec3(sx+.5,feet+1,sz+.5),Direction.UP,support,false)); io.github.bogdanvelicu.kelpie.util.game.HandSwing.afterUse(mc.player,InteractionResult.SUCCESS);});
            c.waitTicks(20);
            check(lastFills.size()==5,"ruler placement expected5 got "+lastFills.size()+" reason="+lastReason);
            for(int dx=1;dx<=5;dx++) check(block(world,new BlockPos(sx+dx,feet,sz),"minecraft:dirt"),"ruler line missing east+"+dx);
            check(world.getServer().computeOnServer(s->count(s.getPlayerList().getPlayers().get(0),Items.DIRT))==0,"Dirt inventory should be spent");
            log("Area Planner live: TOP click placed "+lastFills.size()+" Dirt east, inventory5->0, reached="+lastFills.get(4).x()+","+lastFills.get(4).y()+","+lastFills.get(4).z());
            BlockPos first=new BlockPos(sx+1,feet,sz);
            aim(c,module,first,Direction.NORTH,new Vec3(sx+1.5,feet+.5,sz));
            c.runOnClient(mc->InputManager.set(module,InputKey.SNEAK,true)); c.waitTicks(4);
            c.runOnClient(mc->{mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(new Vec3(sx+1.5,feet+.5,sz),Direction.NORTH,first,false)); io.github.bogdanvelicu.kelpie.util.game.HandSwing.afterUse(mc.player,InteractionResult.SUCCESS);});
            c.waitTicks(20); c.runOnClient(mc->InputManager.set(module,InputKey.SNEAK,false)); c.waitTicks(4);
            check(lastCollect!=null&&lastCollect.blocks().size()==5,"Organised Builder expected5 collected got "+(lastCollect==null?0:lastCollect.blocks().size())+" reason="+(lastCollect==null?"null":lastCollect.reason()));
            check(stored.get()==5,"ruler storage should hold5, got "+stored.get());
            for(int dx=1;dx<=5;dx++) check(block(world,new BlockPos(sx+dx,feet,sz),"minecraft:air"),"ruler collect left block east+"+dx);
            log("Organised Builder live: sneak-right-click collected "+lastCollect.blocks().size()+" contiguous Dirt into ruler storage="+stored.get()+"; line now air");
            aim(c,module,support,Direction.UP,new Vec3(sx+.5,feet+1.04,sz+.5));
            c.runOnClient(mc->{mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(new Vec3(sx+.5,feet+1,sz+.5),Direction.UP,support,false)); io.github.bogdanvelicu.kelpie.util.game.HandSwing.afterUse(mc.player,InteractionResult.SUCCESS);});
            c.waitTicks(20);
            check(lastFills.size()==5&&stored.get()==0,"ruler storage-funded placement expected5 storage0 got fills="+lastFills.size()+" storage="+stored.get()+" reason="+lastReason);
            for(int dx=1;dx<=5;dx++) check(block(world,new BlockPos(sx+dx,feet,sz),"minecraft:dirt"),"storage-funded line missing east+"+dx);
            log("Area Planner live storage-funded: inventory0 storage5->0 placed "+lastFills.size()+" Dirt; PASS test-implemented Builder Ruler only");
            // Put the InfiniDirt Wand test item inside ruler storage, clear the previous Dirt line as fixture reset,
            // then place another row with zero Dirt inventory/storage and a small virtual purse.
            world.getServer().runOnServer(s->{for(int dx=1;dx<=5;dx++) s.overworld().setBlockAndUpdate(new BlockPos(sx+dx,feet,sz),Blocks.AIR.defaultBlockState()); s.overworld().setBlockAndUpdate(new BlockPos(sx,feet,sz+1),Blocks.STONE.defaultBlockState()); s.overworld().setBlockAndUpdate(new BlockPos(sx+4,feet,sz+1),Blocks.STONE.defaultBlockState());});
            world.getConnection().waitForClientboundPackets(); c.waitTicks(15); stored.set(0); infiniInRuler.set(true); purse.set(3); lastFills=List.of(); lastCoinsUsed=0;
            BlockPos support2=new BlockPos(sx,feet,sz+1); aim(c,module,support2,Direction.UP,new Vec3(sx+.5,feet+1.04,sz+1.5));
            c.runOnClient(mc->{mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(new Vec3(sx+.5,feet+1,sz+1.5),Direction.UP,support2,false)); io.github.bogdanvelicu.kelpie.util.game.HandSwing.afterUse(mc.player,InteractionResult.SUCCESS);});
            c.waitTicks(20);
            check(lastFills.size()==3&&lastCoinsUsed==3&&purse.get()==0&&stored.get()==0,"InfiniDirt-in-ruler placement expected3 Dirt costing3 coins, got fills="+lastFills.size()+" coins="+lastCoinsUsed+" purse="+purse.get()+" storage="+stored.get()+" reason="+lastReason);
            for(int dx=1;dx<=3;dx++) check(block(world,new BlockPos(sx+dx,feet,sz+1),"minecraft:dirt"),"InfiniDirt-funded line missing east+"+dx);
            check(infiniInRuler.get(),"InfiniDirt Wand must remain stored, not consumed as Dirt");
            log("Area Planner with InfiniDirt Wand INSIDE ruler storage: inventory Dirt0 storage Dirt0 -> placed "+lastFills.size()+" Dirt, virtual purse3->0 at one coin per block, InfiniDirt item still stored; PASS test implementation only");
            c.takeScreenshot("builder_ruler_line_live");
        }
    }
    private static void aim(ClientGameTestContext c,SkyAgentModule m,BlockPos support,Direction dir,Vec3 point){
        c.runOnClient(mc->RotationManager.lookAt(m,point,RotationManager.PRIORITY_AIM,25f));
        for(int i=0;i<100;i++){ final int n=i; if(c.computeOnClient(mc->RotationManager.isOnTarget(2.5f)&&mc.hitResult instanceof BlockHitResult live&&live.getBlockPos().equals(support)&&live.getDirection()==dir)) return; c.waitTicks(1); }
        throw new AssertionError("live crosshair never saw "+support.toShortString()+" "+dir);
    }
    private static void apply(net.minecraft.server.MinecraftServer s,boolean collecting,BlockPos origin,Direction dir,float yaw){
        ServerLevel level=s.overworld(); ServerPlayer p=s.getPlayerList().getPlayers().get(0); BuilderRulerModel.Facing facing=facing(yaw);
        BuilderRulerModel.World w=new BuilderRulerModel.World(){
            public boolean replaceable(int x,int y,int z){BlockState st=level.getBlockState(new BlockPos(x,y,z));return st.isAir()||st.canBeReplaced();}
            public boolean blockAt(int x,int y,int z,String id){return BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(x,y,z)).getBlock()).toString().equals(id);}
        };
        if(collecting){
            BuilderRulerModel.NamedWorld named=new BuilderRulerModel.NamedWorld(){
                public boolean replaceable(int x,int y,int z){return w.replaceable(x,y,z);} public boolean blockAt(int x,int y,int z,String id){return w.blockAt(x,y,z,id);}
                public String idAt(int x,int y,int z){BlockState st=level.getBlockState(new BlockPos(x,y,z));return st.isAir()?null:BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();}
            };
            var col=BuilderRulerModel.planCollect(origin.getX(),origin.getY(),origin.getZ(),facing,241,named);
            for(var t:col.blocks()) level.setBlockAndUpdate(new BlockPos(t.x(),t.y(),t.z()),Blocks.AIR.defaultBlockState());
            stored.addAndGet(col.blocks().size()); lastCollect=col; lastReason=col.reason(); log("ruler server collect origin="+origin.toShortString()+" facing="+facing+" count="+col.blocks().size()+" reason="+col.reason()); return;
        }
        BuilderRulerModel.ClickFace face=dir==Direction.UP?BuilderRulerModel.ClickFace.TOP:dir==Direction.DOWN?BuilderRulerModel.ClickFace.BOTTOM:dir==Direction.NORTH?BuilderRulerModel.ClickFace.NORTH:dir==Direction.SOUTH?BuilderRulerModel.ClickFace.SOUTH:dir==Direction.EAST?BuilderRulerModel.ClickFace.EAST:BuilderRulerModel.ClickFace.WEST;
        var funded=BuilderRulerModel.planPlacementWithInfiniDirt("minecraft:dirt",origin.getX(),origin.getY(),origin.getZ(),face,facing,5,count(p,Items.DIRT),stored.get(),infiniInRuler.get(),purse.get(),w); var plan=funded.placement();
        if(plan.placed()){for(var t:plan.fills()) level.setBlockAndUpdate(new BlockPos(t.x(),t.y(),t.z()),Blocks.DIRT.defaultBlockState()); consume(p,Items.DIRT,plan.inventoryUsed()); stored.addAndGet(-plan.storageUsed()); purse.set(funded.purseAfter());}
        lastFills=plan.fills(); lastReason=plan.reason(); lastCoinsUsed=funded.coinsUsed(); log("ruler server place origin="+origin.toShortString()+" face="+face+" facing="+facing+" fills="+plan.fills().size()+" invUsed="+plan.inventoryUsed()+" storageUsed="+plan.storageUsed()+" coinsUsed="+funded.coinsUsed()+" infiniStored="+infiniInRuler.get()+" reason="+plan.reason());
    }
    private static BuilderRulerModel.Facing facing(float yaw){int q=Math.floorMod(Math.round(yaw/90f),4);return q==0?BuilderRulerModel.Facing.SOUTH:q==1?BuilderRulerModel.Facing.WEST:q==2?BuilderRulerModel.Facing.NORTH:BuilderRulerModel.Facing.EAST;}
    private static ItemStack ruler(){ItemStack s=new ItemStack(Items.STICK);s.set(DataComponents.CUSTOM_NAME,Component.literal("Builder's Ruler"));s.set(DataComponents.LORE,new ItemLore(List.of(Component.literal("SkyAgent original server-side test implementation - not real Hypixel item"))));CompoundTag t=new CompoundTag();t.putBoolean("kelpie_test_ruler",true);s.set(DataComponents.CUSTOM_DATA,CustomData.of(t));return s;}
    private static int count(ServerPlayer p,Item item){int n=0;for(int i=0;i<p.getInventory().getContainerSize();i++){ItemStack s=p.getInventory().getItem(i);if(s.is(item))n+=s.getCount();}return n;}
    private static void consume(ServerPlayer p,Item item,int n){int left=n;for(int i=0;i<p.getInventory().getContainerSize()&&left>0;i++){ItemStack s=p.getInventory().getItem(i);if(!s.is(item))continue;int take=Math.min(left,s.getCount());s.shrink(take);left-=take;if(s.isEmpty())p.getInventory().setItem(i,ItemStack.EMPTY);}p.getInventory().setChanged();}
    private static boolean block(TestSingleplayerContext w,BlockPos pos,String id){return w.getServer().computeOnServer(s->BuiltInRegistries.BLOCK.getKey(s.overworld().getBlockState(pos).getBlock()).toString().equals(id));}
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private static void log(String s){System.out.println("[gametest][rulertest] "+s);}
}
