package io.github.bogdanvelicu.kelpie.gametest;

import io.github.bogdanvelicu.kelpie.agent.build.*;
import io.github.bogdanvelicu.kelpie.agent.SkyAgentModule;
import io.github.bogdanvelicu.kelpie.util.rotation.RotationManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

/** Live actual-crosshair verification of our state-aware placement adapter (one Glass face-realistic placement). */
public class StateAwarePlacementGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext c){
        if(Suites.skip("stateplacement")) return;
        try(TestSingleplayerContext world=c.worldBuilder().create()){
            world.getConnection().waitForChunksRender();
            int[] b=c.computeOnClient(mc->new int[]{mc.player.getBlockX(),mc.player.getBlockY(),mc.player.getBlockZ()}); int bx=b[0],feet=b[1],bz=b[2],sx=bx+2,sz=bz;
            world.getServer().runOnServer(s->s.overworld().setBlockAndUpdate(new BlockPos(sx,feet,sz),Blocks.STONE.defaultBlockState()));
            world.getConnection().waitForClientboundPackets(); c.waitTicks(20);
            SkyAgentModule module=c.computeOnClient(mc->io.github.bogdanvelicu.kelpie.module.ModuleManager.get(SkyAgentModule.class)); c.computeOnClient(mc->{module.setEnabled(true);return true;});
            BlockPos support=new BlockPos(sx,feet,sz);
            c.runOnClient(mc->RotationManager.lookAt(module,new Vec3(sx+.5,feet+1.04,sz+.5),RotationManager.PRIORITY_AIM,25f));
            for(int i=0;i<100;i++){if(c.computeOnClient(mc->RotationManager.isOnTarget(2.5f)&&mc.hitResult instanceof BlockHitResult live&&live.getBlockPos().equals(support)&&live.getDirection()==Direction.UP))break;c.waitTicks(1);if(i==99)throw new AssertionError("live crosshair never saw Stone support top");}
            BlockHitResult observed=c.computeOnClient(mc->(BlockHitResult)mc.hitResult);
            BlockPos target=support.above();
            AtomicReference<StateAwarePlacementRuntime.Result> result=new AtomicReference<>();
            world.getServer().runOnServer(s->{ServerPlayer p=s.getPlayerList().getPlayers().get(0);result.set(StateAwarePlacementRuntime.place(s.overworld(),p,target,BlockStateSpec.parse("minecraft:glass"),observed));});
            check(result.get()!=null&&result.get().placed(),"state-aware Glass placement failed: "+result.get());
            check(world.getServer().computeOnServer(s->s.overworld().getBlockState(target).is(Blocks.GLASS)),"Glass not present server-side at target");
            log("LIVE actual crosshair UP on Stone support -> StateAwarePlacementRuntime placed exact minecraft:glass at "+target.toShortString()+"; observed="+observed.getBlockPos().toShortString()+" "+observed.getDirection()+" reason="+result.get().reason());
            AtomicReference<StateAwarePlacementRuntime.Result> bad=new AtomicReference<>();
            world.getServer().runOnServer(s->{ServerPlayer p=s.getPlayerList().getPlayers().get(0);bad.set(StateAwarePlacementRuntime.place(s.overworld(),p,target.above(),BlockStateSpec.parse("minecraft:glass"),observed));});
            check(bad.get()!=null&&!bad.get().placed()&&bad.get().reason().equals("target_not_adjacent_to_observed_face"),"wrong adjacency should be rejected: "+bad.get());
            log("NEGATIVE PASS: non-adjacent target with stale observed face rejected reason="+bad.get().reason()+"; no second Glass placed");
            log("PASS live state-aware adapter for Glass only; Ladder/Button/FenceGate/Heads still pending actual live placement checks");
        }
    }
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);} private static void log(String s){System.out.println("[gametest][stateplacement] "+s);}
}
