package io.github.bogdanvelicu.kelpie.gametest;

import io.github.bogdanvelicu.kelpie.agent.SkyAgentModule;
import io.github.bogdanvelicu.kelpie.agent.build.InfiniDirtWandModel;
import io.github.bogdanvelicu.kelpie.util.rotation.RotationManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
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

/** FLAT live test of our original InfiniDirt Wand test implementation (virtual purse; not real Hypixel item). */
public class InfiniDirtWandGameTest implements FabricClientGameTest {
    private static final AtomicBoolean REGISTERED=new AtomicBoolean(false);
    private static volatile InfiniDirtWandModel.Direct last=null;
    private static final AtomicInteger purse=new AtomicInteger(5);
    @Override public void runTest(ClientGameTestContext c){
        if(Suites.skip("infinidirt")) return;
        if(REGISTERED.compareAndSet(false,true)) UseBlockCallback.EVENT.register((player,level,hand,hit)->{
            if(!(level instanceof ClientLevel)||!player.getItemInHand(hand).getHoverName().getString().equals("InfiniDirt Wand")) return InteractionResult.PASS;
            Minecraft mc=Minecraft.getInstance();
            if(!(mc.hitResult instanceof BlockHitResult live)||!live.getBlockPos().equals(hit.getBlockPos())||live.getDirection()!=hit.getDirection()||mc.player.getEyePosition().distanceToSqr(live.getLocation())>20.25){log("InfiniDirt DENIED stale face/reach");return InteractionResult.PASS;}
            var server=mc.getSingleplayerServer(); if(server==null) return InteractionResult.PASS;
            BlockPos origin=hit.getBlockPos(); Direction dir=hit.getDirection(); server.execute(()->apply(server,origin,dir)); return InteractionResult.SUCCESS;
        });
        try(TestSingleplayerContext world=c.worldBuilder().create()){
            world.getConnection().waitForChunksRender();
            int[] b=c.computeOnClient(mc->new int[]{mc.player.getBlockX(),mc.player.getBlockY(),mc.player.getBlockZ()}); int sx=b[0]+3,feet=b[1],sz=b[2]+1;
            world.getServer().runCommand("fill "+(sx-2)+" "+feet+" "+(sz-2)+" "+(sx+8)+" "+(feet+6)+" "+(sz+6)+" minecraft:air");
            world.getServer().runOnServer(s->{ServerPlayer p=s.getPlayerList().getPlayers().get(0);p.getInventory().clearContent();p.getInventory().setItem(8,wand());s.overworld().setBlockAndUpdate(new BlockPos(sx,feet,sz),Blocks.STONE.defaultBlockState());p.getInventory().setChanged();});
            world.getConnection().waitForClientboundPackets(); c.waitTicks(25); purse.set(5); last=null;
            SkyAgentModule module=c.computeOnClient(mc->io.github.bogdanvelicu.kelpie.module.ModuleManager.get(SkyAgentModule.class)); check(module!=null,"module missing"); c.computeOnClient(mc->{module.setEnabled(true);return true;});
            BlockPos support=new BlockPos(sx,feet,sz);
            c.runOnClient(mc->io.github.bogdanvelicu.kelpie.util.input.InputManager.selectHotbar(8)); c.waitTicks(2);
            c.runOnClient(mc->RotationManager.lookAt(module,new Vec3(sx+.5,feet+1.04,sz+.5),RotationManager.PRIORITY_AIM,25f));
            for(int i=0;i<100;i++){if(c.computeOnClient(mc->RotationManager.isOnTarget(2.5f)&&mc.hitResult instanceof BlockHitResult live&&live.getBlockPos().equals(support)&&live.getDirection()==Direction.UP))break;c.waitTicks(1);if(i==99)throw new AssertionError("crosshair never saw support top");}
            c.runOnClient(mc->{mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(new Vec3(sx+.5,feet+1,sz+.5),Direction.UP,support,false));io.github.bogdanvelicu.kelpie.util.game.HandSwing.afterUse(mc.player,InteractionResult.SUCCESS);});
            c.waitTicks(20);
            check(last!=null&&last.placed(),"InfiniDirt direct placement failed: "+(last==null?"null":last.reason()));
            BlockPos target=new BlockPos(sx,feet+1,sz);
            check(world.getServer().computeOnServer(s->s.overworld().getBlockState(target).is(Blocks.DIRT)),"Dirt block not placed at "+target.toShortString());
            check(purse.get()==4,"virtual purse should be 4 after one block, got "+purse.get());
            check(world.getServer().computeOnServer(s->s.getPlayerList().getPlayers().get(0).getInventory().getItem(8).getHoverName().getString().equals("InfiniDirt Wand")),"wand should remain inventory");
            log("InfiniDirt live: TOP click placed one real minecraft:dirt at "+target.toShortString()+" with zero Dirt items in inventory; virtual purse 5->4; item remained. PASS original test implementation only, not real Hypixel item");
            c.takeScreenshot("infinidirt_wand_live");
        }
    }
    private static void apply(net.minecraft.server.MinecraftServer s,BlockPos origin,Direction dir){
        ServerLevel l=s.overworld(); InfiniDirtWandModel.Normal n=dir==Direction.UP?InfiniDirtWandModel.Normal.UP:dir==Direction.DOWN?InfiniDirtWandModel.Normal.DOWN:dir==Direction.NORTH?InfiniDirtWandModel.Normal.NORTH:dir==Direction.SOUTH?InfiniDirtWandModel.Normal.SOUTH:dir==Direction.EAST?InfiniDirtWandModel.Normal.EAST:InfiniDirtWandModel.Normal.WEST;
        InfiniDirtWandModel.World w=new InfiniDirtWandModel.World(){
            public boolean air(int x,int y,int z){return l.getBlockState(new BlockPos(x,y,z)).isAir();}
            public boolean ordinaryFullSolidSupport(int x,int y,int z){BlockState st=l.getBlockState(new BlockPos(x,y,z));return st.isSolid()&&!st.is(Blocks.FARMLAND)&&!st.is(Blocks.GLOWSTONE);}
        };
        var r=InfiniDirtWandModel.place(origin.getX(),origin.getY(),origin.getZ(),n,purse.get(),w);
        if(r.placed()){l.setBlockAndUpdate(new BlockPos(r.targetX(),r.targetY(),r.targetZ()),Blocks.DIRT.defaultBlockState());purse.set(r.purseAfter());}
        last=r; log("InfiniDirt server origin="+origin.toShortString()+" dir="+dir+" placed="+r.placed()+" target="+r.targetX()+","+r.targetY()+","+r.targetZ()+" coins="+r.coinsSpent()+" purseAfter="+r.purseAfter()+" reason="+r.reason());
    }
    private static ItemStack wand(){ItemStack s=new ItemStack(Items.STICK);s.set(DataComponents.CUSTOM_NAME,Component.literal("InfiniDirt Wand"));s.set(DataComponents.LORE,new ItemLore(List.of(Component.literal("SkyAgent original server-side test implementation - not real Hypixel item"))));CompoundTag t=new CompoundTag();t.putBoolean("kelpie_test_infinidirt",true);s.set(DataComponents.CUSTOM_DATA,CustomData.of(t));return s;}
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);} private static void log(String s){System.out.println("[gametest][infinidirt] "+s);}
}
