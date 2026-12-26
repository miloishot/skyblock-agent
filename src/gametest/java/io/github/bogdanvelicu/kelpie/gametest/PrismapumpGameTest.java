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

/** FLAT live test of our original Prismapump test implementation; not real Hypixel item behavior. */
public class PrismapumpGameTest implements FabricClientGameTest {
    private static final AtomicBoolean REGISTERED=new AtomicBoolean(false);
    private static volatile PrismapumpModel.Result last=null;
    @Override public void runTest(ClientGameTestContext c){
        if(Suites.skip("pumptest")) return;
        if(REGISTERED.compareAndSet(false,true)) UseBlockCallback.EVENT.register((player,level,hand,hit)->{
            if(!(level instanceof ClientLevel)||!player.getItemInHand(hand).getHoverName().getString().equals("Prismapump")) return InteractionResult.PASS;
            Minecraft mc=Minecraft.getInstance();
            if(!(mc.hitResult instanceof BlockHitResult live)||!live.getBlockPos().equals(hit.getBlockPos())||live.getDirection()!=hit.getDirection()||mc.player.getEyePosition().distanceToSqr(live.getLocation())>20.25){log("pump DENIED stale face/reach");return InteractionResult.PASS;}
            var server=mc.getSingleplayerServer(); if(server==null) return InteractionResult.PASS;
            BlockPos origin=hit.getBlockPos(); float yaw=player.getYRot();
            server.execute(()->apply(server,origin,yaw)); return InteractionResult.SUCCESS;
        });
        try(TestSingleplayerContext world=c.worldBuilder().create()){
            world.getConnection().waitForChunksRender();
            int[] b=c.computeOnClient(mc->new int[]{mc.player.getBlockX(),mc.player.getBlockY(),mc.player.getBlockZ()}); int bx=b[0],feet=b[1],bz=b[2],sx=bx+3,sz=bz+1;
            world.getServer().runCommand("fill "+(bx-2)+" "+feet+" "+(bz-2)+" "+(bx+12)+" "+(feet+5)+" "+(bz+8)+" minecraft:air");
            world.getServer().runOnServer(s->{
                ServerPlayer p=s.getPlayerList().getPlayers().get(0); p.getInventory().clearContent(); p.getInventory().setItem(8,pump());
                s.overworld().setBlockAndUpdate(new BlockPos(sx,feet,sz),Blocks.STONE.defaultBlockState()); p.getInventory().setChanged();
                s.overworld().setBlockAndUpdate(new BlockPos(sx+4,feet,sz),Blocks.STONE.defaultBlockState());
            });
            world.getConnection().waitForClientboundPackets(); c.waitTicks(25); last=null;
            SkyAgentModule module=c.computeOnClient(mc->io.github.bogdanvelicu.kelpie.module.ModuleManager.get(SkyAgentModule.class)); check(module!=null,"module missing"); c.computeOnClient(mc->{module.setEnabled(true);return true;});
            BlockPos support=new BlockPos(sx,feet,sz);
            aim(c,module,support,new Vec3(sx+.5,feet+1.04,sz+.5));
            c.runOnClient(mc->InputManagerBridge.select(8)); c.waitTicks(2);
            c.runOnClient(mc->{mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(new Vec3(sx+.5,feet+1,sz+.5),Direction.UP,support,false)); io.github.bogdanvelicu.kelpie.util.game.HandSwing.afterUse(mc.player,InteractionResult.SUCCESS);});
            c.waitTicks(20);
            check(last!=null&&last.accepted()&&last.waterCells().size()==3,"pump expected3 water cells, got "+(last==null?"null":last.waterCells().size()+" reason="+last.reason()));
            for(int dx=1;dx<=3;dx++) check(block(world,new BlockPos(sx+dx,feet,sz),Blocks.WATER),"pumped water missing east+"+dx);
            check(block(world,new BlockPos(sx+4,feet,sz),Blocks.STONE),"stone obstacle at east+4 should remain untouched");
            log("Prismapump live: TOP click facing EAST, solid support; 3 real WATER sources placed east+1..+3, stopped before obstacle at east+4, reason="+last.reason()+"; item remained inventory="+(world.getServer().computeOnServer(s->s.getPlayerList().getPlayers().get(0).getInventory().getItem(8).getHoverName().getString())));
            log("PASS original server-side Prismapump test implementation only; not real Hypixel item");
            c.takeScreenshot("prismapump_water_line_live");
        }
    }
    private static void aim(ClientGameTestContext c,SkyAgentModule m,BlockPos support,Vec3 point){
        c.runOnClient(mc->RotationManager.lookAt(m,point,RotationManager.PRIORITY_AIM,25f));
        for(int i=0;i<100;i++){if(c.computeOnClient(mc->RotationManager.isOnTarget(2.5f)&&mc.hitResult instanceof BlockHitResult live&&live.getBlockPos().equals(support)&&live.getDirection()==Direction.UP))return;c.waitTicks(1);}
        throw new AssertionError("live crosshair never saw support UP "+support.toShortString());
    }
    private static void apply(net.minecraft.server.MinecraftServer s,BlockPos origin,float yaw){
        ServerLevel level=s.overworld(); BuilderRulerModel.Facing facing=facing(yaw);
        PrismapumpModel.World w=new PrismapumpModel.World(){
            public boolean air(int x,int y,int z){return level.getBlockState(new BlockPos(x,y,z)).isAir();}
            public boolean solidSupportBelow(int x,int y,int z){ BlockState st=level.getBlockState(new BlockPos(x,y,z)); if(origin.getX()==x&&origin.getY()==y&&origin.getZ()==z) return !st.isAir()&&st.isSolid(); return level.getBlockState(new BlockPos(x,y-1,z)).isSolid(); }
        };
        var r=PrismapumpModel.plan(origin.getX(),origin.getY(),origin.getZ(),facing,5,w);
        if(r.accepted()) for(var cell:r.waterCells()) level.setBlockAndUpdate(new BlockPos(cell.x(),cell.y(),cell.z()),Blocks.WATER.defaultBlockState());
        last=r; log("pump server origin="+origin.toShortString()+" facing="+facing+" water="+r.waterCells().size()+" reason="+r.reason());
    }
    private static BuilderRulerModel.Facing facing(float yaw){int q=Math.floorMod(Math.round(yaw/90f),4);return q==0?BuilderRulerModel.Facing.SOUTH:q==1?BuilderRulerModel.Facing.WEST:q==2?BuilderRulerModel.Facing.NORTH:BuilderRulerModel.Facing.EAST;}
    private static ItemStack pump(){ItemStack s=new ItemStack(Items.STICK);s.set(DataComponents.CUSTOM_NAME,Component.literal("Prismapump"));s.set(DataComponents.LORE,new ItemLore(List.of(Component.literal("SkyAgent original server-side test implementation - not real Hypixel item"))));CompoundTag t=new CompoundTag();t.putBoolean("kelpie_test_pump",true);s.set(DataComponents.CUSTOM_DATA,CustomData.of(t));return s;}
    private static boolean block(TestSingleplayerContext w,BlockPos pos,net.minecraft.world.level.block.Block block){return w.getServer().computeOnServer(s->s.overworld().getBlockState(pos).is(block));}
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private static void log(String s){System.out.println("[gametest][pumptest] "+s);}
    /** Local alias keeps the hotbar switch identical to other tests without exposing InputManager internals here. */
    private static final class InputManagerBridge { static void select(int slot){io.github.bogdanvelicu.kelpie.util.input.InputManager.selectHotbar(slot); } }
}
