package io.github.bogdanvelicu.kelpie.gametest;

import io.github.bogdanvelicu.kelpie.agent.SkyAgentModule;
import io.github.bogdanvelicu.kelpie.agent.build.*;
import io.github.bogdanvelicu.kelpie.util.rotation.RotationManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import java.util.*;
import java.util.concurrent.atomic.*;

/** Live actual left-click break on mature Wheat + our original server-side Replenish test-tool implementation. */
public class ReplenishLiveGameTest implements FabricClientGameTest {
    private static final AtomicBoolean REGISTERED=new AtomicBoolean(false);
    private static final AtomicReference<ReplenishHarvestModel.Result> LAST=new AtomicReference<>();
    private static final AtomicInteger AFTER_COUNT=new AtomicInteger(), AFTER_SEEDS=new AtomicInteger();
    private static final String TOOL_NAME="Replenish Test Hoe";
    @Override public void runTest(ClientGameTestContext c){
        if(Suites.skip("replenishlive")) return;
        if(REGISTERED.compareAndSet(false,true)) PlayerBlockBreakEvents.AFTER.register((world,player,pos,state,blockEntity)->{
            if(!(world instanceof ServerLevel level)||!(player instanceof ServerPlayer p))return;
            if(!p.getMainHandItem().getHoverName().getString().equals(TOOL_NAME))return;
            if(!(state.is(Blocks.WHEAT)))return; int age=state.getValue(CropBlock.AGE); if(age!=7)return;
            int seeds=count(p,Items.WHEAT_SEEDS); var r=ReplenishHarvestModel.harvest(ReplenishHarvestModel.Crop.WHEAT,age,seeds,true);
            if(r.replanted()){level.setBlockAndUpdate(pos,Blocks.WHEAT.defaultBlockState());consume(p,Items.WHEAT_SEEDS,r.replacementsUsed());LAST.set(r);AFTER_SEEDS.set(count(p,Items.WHEAT_SEEDS));AFTER_COUNT.incrementAndGet();log("AFTER live mature wheat break at "+pos.toShortString()+" -> test-tool Replenish auto-replanted age0; seeds="+seeds+"->"+AFTER_SEEDS.get());}
        });
        try(TestSingleplayerContext world=c.worldBuilder().create()){
            world.getConnection().waitForChunksRender();
            int[] b=c.computeOnClient(mc->new int[]{mc.player.getBlockX(),mc.player.getBlockY(),mc.player.getBlockZ()}); int sx=b[0]+2,feet=b[1],sz=b[2];
            world.getServer().runCommand("fill "+(sx-1)+" "+feet+" "+(sz-1)+" "+(sx+1)+" "+(feet+2)+" "+(sz+1)+" minecraft:air");
            world.getServer().runOnServer(s->{
                ServerPlayer p=s.getPlayerList().getPlayers().get(0); p.getInventory().clearContent(); p.getInventory().setItem(0,new ItemStack(Items.WHEAT_SEEDS,2));
                ItemStack tool=new ItemStack(Items.STICK); tool.set(DataComponents.CUSTOM_NAME,Component.literal(TOOL_NAME)); p.getInventory().setItem(2,tool); p.getInventory().setChanged();
                BlockPos pos=new BlockPos(sx,feet,sz); s.overworld().setBlockAndUpdate(pos.below(),Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE,7)); s.overworld().setBlockAndUpdate(pos,Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE,7));
            });
            world.getConnection().waitForClientboundPackets(); c.waitTicks(15); LAST.set(null); AFTER_COUNT.set(0); AFTER_SEEDS.set(0);
            SkyAgentModule module=c.computeOnClient(mc->io.github.bogdanvelicu.kelpie.module.ModuleManager.get(SkyAgentModule.class)); c.computeOnClient(mc->{module.setEnabled(true);return true;});
            BlockPos target=new BlockPos(sx,feet,sz); c.runOnClient(mc->RotationManager.lookAt(module,new Vec3(sx+.5,feet+.55,sz+.5),RotationManager.PRIORITY_AIM,25f));
            for(int i=0;i<100;i++){if(c.computeOnClient(mc->mc.hitResult instanceof BlockHitResult live&&live.getBlockPos().equals(target)))break;c.waitTicks(1);if(i==99)throw new AssertionError("crosshair never saw mature wheat at "+target);}
            c.runOnClient(mc->io.github.bogdanvelicu.kelpie.util.input.InputManager.selectHotbar(2)); c.waitTicks(3);
            c.runOnClient(mc->{if(!io.github.bogdanvelicu.kelpie.util.input.InputManager.hold(module,io.github.bogdanvelicu.kelpie.util.input.InputKey.ATTACK))throw new AssertionError("attack hold refused");});
            for(int i=0;i<120&&LAST.get()==null;i++)c.waitTicks(1);
            c.runOnClient(mc->io.github.bogdanvelicu.kelpie.util.input.InputManager.release(module,io.github.bogdanvelicu.kelpie.util.input.InputKey.ATTACK));
            c.waitTicks(2);
            var r=LAST.get(); check(r!=null&&AFTER_COUNT.get()==1,"test-tool Replenish event did not run: "+r+" count="+AFTER_COUNT.get());
            check(r.replanted()&&r.newAge()==0&&r.replacementsUsed()==1,"model outcome wrong "+r);
            check(world.getServer().computeOnServer(s->{BlockState st=s.overworld().getBlockState(target);return st.is(Blocks.WHEAT)&&st.getValue(CropBlock.AGE)==0;}),"server did not retain immature Wheat age0 after live break/replant");
            check(AFTER_SEEDS.get()==1,"expected one replacement seed consumed from inventory2->1 got "+AFTER_SEEDS.get());
            log("PASS live left-click mature Wheat on real server -> original test-tool Replenish hook auto-replanted WHEAT[age=0], inventory seeds2->1; not real Hypixel enchant/item");
        }
    }
    private static int count(ServerPlayer p,Item item){int n=0;for(int i=0;i<p.getInventory().getContainerSize();i++){ItemStack s=p.getInventory().getItem(i);if(s.is(item))n+=s.getCount();}return n;}
    private static void consume(ServerPlayer p,Item item,int n){int left=n;for(int i=0;i<p.getInventory().getContainerSize()&&left>0;i++){ItemStack s=p.getInventory().getItem(i);if(!s.is(item))continue;int take=Math.min(left,s.getCount());s.shrink(take);left-=take;if(s.isEmpty())p.getInventory().setItem(i,ItemStack.EMPTY);}p.getInventory().setChanged();}
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);} private static void log(String s){System.out.println("[gametest][replenishlive] "+s);}
}
