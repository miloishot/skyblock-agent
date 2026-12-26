package io.github.bogdanvelicu.kelpie.gametest;

import io.github.bogdanvelicu.kelpie.agent.SkyAgentModule;
import io.github.bogdanvelicu.kelpie.agent.build.*;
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

/** LIVE original Builder's Wand test implementation with InfiniDirt Wand passive inside wand storage. */
public class BuilderWandInfiniDirtGameTest implements FabricClientGameTest {
    private static final AtomicBoolean REGISTERED=new AtomicBoolean(false);
    private static final AtomicInteger purse=new AtomicInteger(0);
    private static final AtomicInteger denials=new AtomicInteger(0);
    private static final AtomicBoolean infiniStored=new AtomicBoolean(true);
    private static volatile BuilderWandModel.FundedPlan last=null;
    @Override public void runTest(ClientGameTestContext c){
        if(Suites.skip("wandinfinidirt")) return;
        if(REGISTERED.compareAndSet(false,true)) UseBlockCallback.EVENT.register((player,level,hand,hit)->{
            if(!(level instanceof ClientLevel)||!player.getItemInHand(hand).getHoverName().getString().equals("Builder's Wand")) return InteractionResult.PASS;
            Minecraft mc=Minecraft.getInstance();
            if(!(mc.hitResult instanceof BlockHitResult live)||!live.getBlockPos().equals(hit.getBlockPos())||live.getDirection()!=hit.getDirection()||mc.player.getEyePosition().distanceToSqr(live.getLocation())>20.25){
                denials.incrementAndGet(); log("wand-double DENIED: outer Builder Wand is not actually looking at requested face; stored InfiniDirt cannot place blindly"); return InteractionResult.PASS;
            }
            var server=mc.getSingleplayerServer(); if(server==null) return InteractionResult.PASS; BlockPos origin=hit.getBlockPos(); Direction dir=hit.getDirection();
            server.execute(()->apply(server,origin,dir)); return InteractionResult.SUCCESS;
        });
        try(TestSingleplayerContext world=c.worldBuilder().create()){
            world.getConnection().waitForChunksRender();
            int[] b=c.computeOnClient(mc->new int[]{mc.player.getBlockX(),mc.player.getBlockY(),mc.player.getBlockZ()}); int bx=b[0],feet=b[1],bz=b[2]; int sx=bx-3,sz=bz;
            world.getServer().runCommand("fill "+(sx-2)+" "+feet+" "+(sz-2)+" "+(bx+3)+" "+(feet+5)+" "+(sz+4)+" minecraft:air");
            world.getServer().runOnServer(s->{
                ServerPlayer p=s.getPlayerList().getPlayers().get(0); p.getInventory().clearContent(); p.getInventory().setItem(8,wand()); p.getInventory().setChanged();
                for(int dy=0;dy<=1;dy++)for(int dx=0;dx<=1;dx++) s.overworld().setBlockAndUpdate(new BlockPos(sx+dx,feet+dy,sz),Blocks.DIRT.defaultBlockState());
            });
            world.getConnection().waitForClientboundPackets(); c.waitTicks(25); purse.set(2); denials.set(0); infiniStored.set(true); last=null;
            SkyAgentModule module=c.computeOnClient(mc->io.github.bogdanvelicu.kelpie.module.ModuleManager.get(SkyAgentModule.class)); check(module!=null,"module missing"); c.computeOnClient(mc->{module.setEnabled(true);return true;});
            BlockPos support=new BlockPos(sx+1,feet,sz); Vec3 aimPoint=new Vec3(sx+2.0,feet+.5,sz+.5);
            c.runOnClient(mc->io.github.bogdanvelicu.kelpie.util.input.InputManager.selectHotbar(8)); c.waitTicks(2);
            c.runOnClient(mc->RotationManager.lookAt(module,aimPoint,RotationManager.PRIORITY_AIM,25f));
            for(int i=0;i<100;i++){if(c.computeOnClient(mc->RotationManager.isOnTarget(2.5f)&&mc.hitResult instanceof BlockHitResult live&&live.getBlockPos().equals(support)&&live.getDirection()==Direction.EAST))break;c.waitTicks(1);if(i==99)throw new AssertionError("crosshair never saw Dirt EAST face "+support.toShortString());}
            c.runOnClient(mc->{mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(aimPoint,Direction.EAST,support,false));io.github.bogdanvelicu.kelpie.util.game.HandSwing.afterUse(mc.player,InteractionResult.SUCCESS);});
            c.waitTicks(20);
            check(last!=null&&last.plan().filled(),"Wand+InfiniDirt expected fills, got "+(last==null?"null":last.plan().reason()));
            check(last.plan().fills().size()==2,"expected connected face extrusion of2 Dirt, got "+last.plan().fills().size()); check(last.coinsUsed()==2&&purse.get()==0,"expected 2 coins spent, purse now "+purse.get()+" coinsUsed="+last.coinsUsed());
            check(last.plan().inventoryUsed()==0&&last.plan().storageUsed()==0,"ordinary inventory/storage Dirt should be0");
            for(int dy=0;dy<=1;dy++){ final int yy=feet+dy; check(world.getServer().computeOnServer(s->s.overworld().getBlockState(new BlockPos(sx+2,yy,sz)).is(Blocks.DIRT)),"funded Dirt missing at dy="+dy); }
            check(infiniStored.get(),"InfiniDirt Wand item must remain stored after funding");
            log("LIVE Wand+stored InfiniDirt: actual crosshair on connected Dirt EAST face -> extruded2 Dirt; inventory Dirt0 storage Dirt0; virtual purse2->0 at1 coin/block; InfiniDirt item still stored; reason="+last.plan().reason());
            // NEGATIVE: outer tool no longer looks at requested face; stored InfiniDirt must not place or charge coins.
            purse.set(2); int beforeDenials=denials.get(); BlockPos other=new BlockPos(sx,feet,sz); Vec3 otherFace=new Vec3(sx+1.0,feet+.5,sz+.5);
            c.runOnClient(mc->{mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(otherFace,Direction.EAST,other,false));io.github.bogdanvelicu.kelpie.util.game.HandSwing.afterUse(mc.player,InteractionResult.SUCCESS);});
            c.waitTicks(15);
            check(denials.get()>beforeDenials,"blind synthetic Wand request was not denied by live crosshair check"); check(purse.get()==2,"blind denial must not spend coins"); check(world.getServer().computeOnServer(s->s.overworld().getBlockState(new BlockPos(sx+3,feet,sz)).isAir()),"blind request placed unexpected Dirt");
            log("NEGATIVE PASS: crosshair still on previous face while synthetic request targeted different Dirt EAST face -> DENIED, purse unchanged2, no block placed; stored InfiniDirt passive only");
            log("PASS original server-side Builder Wand + stored InfiniDirt test implementation only; not real Hypixel item");
            c.takeScreenshot("builder_wand_infinidirt_live");
        }
    }
    private static void apply(net.minecraft.server.MinecraftServer s,BlockPos origin,Direction dir){
        ServerLevel l=s.overworld(); ServerPlayer p=s.getPlayerList().getPlayers().get(0);
        BuilderWandModel.Face f=dir==Direction.UP?BuilderWandModel.Face.TOP:dir==Direction.DOWN?BuilderWandModel.Face.BOTTOM:dir==Direction.NORTH?BuilderWandModel.Face.NORTH:dir==Direction.SOUTH?BuilderWandModel.Face.SOUTH:dir==Direction.EAST?BuilderWandModel.Face.EAST:BuilderWandModel.Face.WEST;
        BuilderWandModel.World w=new BuilderWandModel.World(){
            public boolean sameType(int x,int y,int z,String id){BlockState st=l.getBlockState(new BlockPos(x,y,z));return st.isSolid()&&BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString().equals(id);}
            public boolean air(int x,int y,int z){return l.getBlockState(new BlockPos(x,y,z)).isAir();}
        };
        var fp=BuilderWandModel.planWithInfiniDirt("minecraft:dirt",origin.getX(),origin.getY(),origin.getZ(),f,countDirt(p),0,infiniStored.get(),purse.get(),w);
        if(fp.plan().filled()){for(var t:fp.plan().fills()) l.setBlockAndUpdate(new BlockPos(t.x(),t.y(),t.z()),Blocks.DIRT.defaultBlockState()); purse.set(fp.purseAfter());}
        last=fp; log("wand server origin="+origin.toShortString()+" face="+f+" fills="+fp.plan().fills().size()+" inv="+fp.plan().inventoryUsed()+" storage="+fp.plan().storageUsed()+" coins="+fp.coinsUsed()+" purseAfter="+fp.purseAfter()+" reason="+fp.plan().reason());
    }
    private static ItemStack wand(){ItemStack s=new ItemStack(Items.STICK);s.set(DataComponents.CUSTOM_NAME,Component.literal("Builder's Wand"));s.set(DataComponents.LORE,new ItemLore(List.of(Component.literal("SkyAgent original server-side test implementation - not real Hypixel item"))));CompoundTag t=new CompoundTag();t.putBoolean("kelpie_test_wand",true);s.set(DataComponents.CUSTOM_DATA,CustomData.of(t));return s;}
    private static int countDirt(ServerPlayer p){int n=0;for(int i=0;i<p.getInventory().getContainerSize();i++){ItemStack st=p.getInventory().getItem(i);if(st.is(Items.DIRT))n+=st.getCount();}return n;}
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);} private static void log(String s){System.out.println("[gametest][wandinfinidirt] "+s);}
}
