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
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import java.util.*;
import java.util.concurrent.atomic.*;

/** FLAT live test of our original Hoe of Greatest Tilling + Basket of Seeds test implementations. */
public class FarmingRowGameTest implements FabricClientGameTest {
    private static final AtomicBoolean REGISTERED=new AtomicBoolean(false);
    private static volatile FarmingRowToolsModel.TillResult lastTill=null;
    private static volatile FarmingRowToolsModel.SowResult lastSow=null;
    @Override public void runTest(ClientGameTestContext c){
        if(Suites.skip("rowtools")) return;
        if(REGISTERED.compareAndSet(false,true)) UseBlockCallback.EVENT.register((player,level,hand,hit)->{
            if(!(level instanceof ClientLevel)) return InteractionResult.PASS; String name=player.getItemInHand(hand).getHoverName().getString();
            if(!name.equals("Hoe of Greatest Tilling")&&!name.equals("Basket of Seeds")) return InteractionResult.PASS;
            Minecraft mc=Minecraft.getInstance();
            if(!(mc.hitResult instanceof BlockHitResult live)||!live.getBlockPos().equals(hit.getBlockPos())||live.getDirection()!=hit.getDirection()||mc.player.getEyePosition().distanceToSqr(live.getLocation())>20.25){log("row tool DENIED stale face/reach");return InteractionResult.PASS;}
            var server=mc.getSingleplayerServer(); if(server==null) return InteractionResult.PASS; BlockPos origin=hit.getBlockPos(); float yaw=player.getYRot();
            server.execute(()->apply(server,name,origin,yaw)); return InteractionResult.SUCCESS;
        });
        try(TestSingleplayerContext world=c.worldBuilder().create()){
            world.getConnection().waitForChunksRender();
            int[] b=c.computeOnClient(mc->new int[]{mc.player.getBlockX(),mc.player.getBlockY(),mc.player.getBlockZ()}); int sx=b[0]+3,feet=b[1],sz=b[2]+1;
            world.getServer().runCommand("fill "+(sx-2)+" "+feet+" "+(sz-2)+" "+(sx+9)+" "+(feet+3)+" "+(sz+3)+" minecraft:air");
            world.getServer().runOnServer(s->{
                ServerPlayer p=s.getPlayerList().getPlayers().get(0); p.getInventory().clearContent(); p.getInventory().setItem(0,new ItemStack(Items.WHEAT_SEEDS,5)); p.getInventory().setItem(2,tool("Hoe of Greatest Tilling")); p.getInventory().setItem(4,tool("Basket of Seeds")); p.getInventory().setChanged();
                for(int dx=0;dx<5;dx++) s.overworld().setBlockAndUpdate(new BlockPos(sx+dx,feet,sz),Blocks.COARSE_DIRT.defaultBlockState());
            });
            world.getConnection().waitForClientboundPackets(); c.waitTicks(25); lastTill=null; lastSow=null;
            SkyAgentModule module=c.computeOnClient(mc->io.github.bogdanvelicu.kelpie.module.ModuleManager.get(SkyAgentModule.class)); check(module!=null,"module missing"); c.computeOnClient(mc->{module.setEnabled(true);return true;});
            BlockPos first=new BlockPos(sx,feet,sz);
            // Farmland's top surface is 15/16 block high; aim on that surface, not above its bounding box, otherwise
            // the shallow ray crosses the lowered surface farther along and hits the next farmland cell.
            aim(c,module,first,new Vec3(sx+.5,feet+0.94,sz+.5));
            c.runOnClient(mc->io.github.bogdanvelicu.kelpie.util.input.InputManager.selectHotbar(2)); c.waitTicks(2);
            c.runOnClient(mc->{mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(new Vec3(sx+.5,feet+1,sz+.5),Direction.UP,first,false));io.github.bogdanvelicu.kelpie.util.game.HandSwing.afterUse(mc.player,InteractionResult.SUCCESS);});
            c.waitTicks(20);
            check(lastTill!=null&&lastTill.targets().size()==5,"Hoe expected5 targets: "+(lastTill==null?"null":lastTill.reason()));
            for(int dx=0;dx<5;dx++){ final int xx=sx+dx; check(world.getServer().computeOnServer(s->s.overworld().getBlockState(new BlockPos(xx,feet,sz)).is(Blocks.FARMLAND)),"farmland missing at dx="+dx); }
            log("Hoe live: unique item name + crosshair UP on first coarse dirt -> whole east row 5 tillable blocks became FARMLAND, reason="+lastTill.reason());
            aim(c,module,first,new Vec3(sx+.5,feet+1.04,sz+.5));
            c.runOnClient(mc->io.github.bogdanvelicu.kelpie.util.input.InputManager.selectHotbar(4)); c.waitTicks(2);
            aim(c,module,first,new Vec3(sx+.5,feet+0.94,sz+.5));
            c.runOnClient(mc->{mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(new Vec3(sx+.5,feet+1,sz+.5),Direction.UP,first,false));io.github.bogdanvelicu.kelpie.util.game.HandSwing.afterUse(mc.player,InteractionResult.SUCCESS);});
            c.waitTicks(20);
            check(lastSow!=null&&lastSow.accepted()&&lastSow.sowings().size()==5,"Basket expected5 sowings: "+(lastSow==null?"null":lastSow.reason()+" used="+lastSow.seedsUsed()));
            for(int dx=0;dx<5;dx++){ final int xx=sx+dx; check(world.getServer().computeOnServer(s->s.overworld().getBlockState(new BlockPos(xx,feet+1,sz)).is(Blocks.WHEAT)),"wheat missing at dx="+dx); }
            check(world.getServer().computeOnServer(s->count(s.getPlayerList().getPlayers().get(0),Items.WHEAT_SEEDS))==0,"wheat seeds should be consumed");
            log("Basket live: crosshair UP on farmland -> 5 real WHEAT age0 crops placed in east row, seeds5->0, consumed="+lastSow.seedsUsed()+", reason="+lastSow.reason());
            log("PASS original server-side Hoe/Basket test implementations only; not real Hypixel items");
            c.takeScreenshot("farming_row_tools_live");
        }
    }
    private static void aim(ClientGameTestContext c,SkyAgentModule m,BlockPos support,Vec3 point){
        c.runOnClient(mc->RotationManager.lookAt(m,point,RotationManager.PRIORITY_AIM,25f));
        for(int i=0;i<100;i++){if(c.computeOnClient(mc->RotationManager.isOnTarget(2.5f)&&mc.hitResult instanceof BlockHitResult live&&live.getBlockPos().equals(support)&&live.getDirection()==Direction.UP))return;c.waitTicks(1);}
        String diag=c.computeOnClient(mc->(mc.hitResult instanceof BlockHitResult live?live.getBlockPos().toShortString()+" "+live.getDirection()+" loc="+live.getLocation():"miss "+mc.hitResult.getType())+" player="+mc.player.position()+" yaw="+String.format(java.util.Locale.ROOT,"%.1f pitch=%.1f",mc.player.getYRot(),mc.player.getXRot()));
        log("aim timeout "+support+" actual "+diag); throw new AssertionError("crosshair never saw top "+support.toShortString()+" actual "+diag);
    }
    private static void apply(net.minecraft.server.MinecraftServer s,String name,BlockPos origin,float yaw){
        ServerLevel level=s.overworld(); ServerPlayer p=s.getPlayerList().getPlayers().get(0); BuilderRulerModel.Facing facing=facing(yaw);
        if(name.equals("Hoe of Greatest Tilling")){
            FarmingRowToolsModel.TillWorld w=new FarmingRowToolsModel.TillWorld(){
                public boolean tillable(int x,int y,int z){BlockState st=level.getBlockState(new BlockPos(x,y,z));return st.is(Blocks.DIRT)||st.is(Blocks.GRASS_BLOCK)||st.is(Blocks.COARSE_DIRT)||st.is(Blocks.PODZOL);}
                public String blockAfterTill(int x,int y,int z){return "minecraft:farmland";}
            };
            var r=FarmingRowToolsModel.tillRow(origin.getX(),origin.getY(),origin.getZ(),facing,20,w);
            // Immediate hydration7 is a test-double convenience so dry farmland cannot randomly revert before sowing.
            for(var t:r.targets()) level.setBlockAndUpdate(new BlockPos(t.x(),t.y(),t.z()),Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE,7));
            lastTill=r; log("Hoe server origin="+origin.toShortString()+" facing="+facing+" tilled="+r.targets().size()+" reason="+r.reason()); return;
        }
        FarmingRowToolsModel.SowWorld w=new FarmingRowToolsModel.SowWorld(){
            public String substrate(int x,int y,int z){BlockState st=level.getBlockState(new BlockPos(x,y,z));return st.is(Blocks.FARMLAND)?"minecraft:farmland[moisture=7]":null;}
            public boolean empty(int x,int y,int z){return level.getBlockState(new BlockPos(x,y,z)).isAir();}
            public String cropBlockId(){return "minecraft:wheat[age=0]";}
        };
        var r=FarmingRowToolsModel.sowRow(origin.getX(),origin.getY(),origin.getZ(),facing,20,count(p,Items.WHEAT_SEEDS),"minecraft:wheat_seeds","minecraft:wheat[age=0]",w);
        if(r.accepted()){for(var t:r.sowings()) level.setBlockAndUpdate(new BlockPos(t.x(),t.y(),t.z()),Blocks.WHEAT.defaultBlockState()); consume(p,Items.WHEAT_SEEDS,r.seedsUsed());}
        lastSow=r; log("Basket server origin="+origin.toShortString()+" facing="+facing+" sowings="+r.sowings().size()+" used="+r.seedsUsed()+" reason="+r.reason());
    }
    private static BuilderRulerModel.Facing facing(float yaw){int q=Math.floorMod(Math.round(yaw/90f),4);return q==0?BuilderRulerModel.Facing.SOUTH:q==1?BuilderRulerModel.Facing.WEST:q==2?BuilderRulerModel.Facing.NORTH:BuilderRulerModel.Facing.EAST;}
    private static ItemStack tool(String name){ItemStack s=new ItemStack(Items.STICK);s.set(DataComponents.CUSTOM_NAME,Component.literal(name));s.set(DataComponents.LORE,new ItemLore(List.of(Component.literal("SkyAgent original server-side test implementation - not real Hypixel item"))));CompoundTag t=new CompoundTag();t.putBoolean("kelpie_test_row_tool",true);s.set(DataComponents.CUSTOM_DATA,CustomData.of(t));return s;}
    private static int count(ServerPlayer p,Item item){int n=0;for(int i=0;i<p.getInventory().getContainerSize();i++){ItemStack s=p.getInventory().getItem(i);if(s.is(item))n+=s.getCount();}return n;}
    private static void consume(ServerPlayer p,Item item,int n){int left=n;for(int i=0;i<p.getInventory().getContainerSize()&&left>0;i++){ItemStack s=p.getInventory().getItem(i);if(!s.is(item))continue;int take=Math.min(left,s.getCount());s.shrink(take);left-=take;if(s.isEmpty())p.getInventory().setItem(i,ItemStack.EMPTY);}p.getInventory().setChanged();}
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);} private static void log(String s){System.out.println("[gametest][rowtools] "+s);}
}
