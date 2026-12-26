package io.github.bogdanvelicu.kelpie.gametest;

import io.github.bogdanvelicu.kelpie.agent.build.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import java.util.*;

/** State-aware runtime physical placement checks for real blueprint fixture states using actual Minecraft states. */
public class FixtureStatePlacementGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext c){
        if(Suites.skip("fixturestates")) return;
        try(TestSingleplayerContext world=c.worldBuilder().create()){
            world.getConnection().waitForChunksRender();
            int[] b=c.computeOnClient(mc->new int[]{mc.player.getBlockX(),mc.player.getBlockY(),mc.player.getBlockZ()}); int bx=b[0],feet=b[1],bz=b[2];
            world.getServer().runOnServer(s->{
                ServerLevel level=s.overworld(); ServerPlayer p=s.getPlayerList().getPlayers().get(0);
                // Work a few cells away from spawn; all observations are within the acting player's survival reach.
                int x=bx,z=bz+2;
                // Ladder: target south of support, observed SOUTH face; ladder facing north hangs against support.
                BlockPos ls=new BlockPos(x-2,feet,z); level.setBlockAndUpdate(ls,Blocks.STONE.defaultBlockState());
                place(level,p,new BlockPos(x-2,feet,z+1),ls,Direction.SOUTH,"minecraft:ladder[facing=north,waterlogged=false]","ladder");
                // Ceiling button: support above target, observed DOWN face.
                BlockPos bs=new BlockPos(x,feet+1,z); level.setBlockAndUpdate(bs,Blocks.STONE.defaultBlockState());
                place(level,p,new BlockPos(x,feet,z),bs,Direction.DOWN,"minecraft:oak_button[face=ceiling,facing=north,powered=false]","ceiling oak button");
                // Fence gates: target above support, observed UP face.
                for(int i=0;i<4;i++){
                    String[] dirs={"east","north","south","west"}; int[] gxs={x-2,x-1,x+1,x+2}; int gx=gxs[i]; BlockPos gs=new BlockPos(gx,feet,z); level.setBlockAndUpdate(gs,Blocks.STONE.defaultBlockState());
                    place(level,p,new BlockPos(gx,feet+1,z),gs,Direction.UP,"minecraft:oak_fence_gate[facing="+dirs[i]+",in_wall=false,open=true,powered=false]","fence gate "+dirs[i]);
                }
                // Player head on floor support and wall head against a side support.
                BlockPos hs=new BlockPos(x+2,feet,z+1); level.setBlockAndUpdate(hs,Blocks.STONE.defaultBlockState());
                place(level,p,new BlockPos(x+2,feet+1,z+1),hs,Direction.UP,"minecraft:player_head[powered=false,rotation=4]","player head");
                BlockPos ws=new BlockPos(x,feet,z+1); level.setBlockAndUpdate(ws,Blocks.STONE.defaultBlockState());
                place(level,p,new BlockPos(x+1,feet,z+1),ws,Direction.EAST,"minecraft:player_wall_head[facing=west,powered=true]","wall head facing west");
            });
            c.waitTicks(10);
            log("PASS fixture state-aware runtime resolved and placed exact Ladder, ceiling Oak Button, 4 Fence Gate orientations, Player Head and Player Wall Head states; runtime confirmed each state immediately after set");
            log("NOTE: these fixture observations are constructed near the server player for component testing; actual-crosshair live check so far covers Glass only");
        }
    }
    private static void place(ServerLevel level,ServerPlayer p,BlockPos target,BlockPos support,Direction observedDir,String state,String label){
        Vec3 loc=new Vec3(support.getX()+.5+observedDir.getStepX()*.5,support.getY()+.5+observedDir.getStepY()*.5,support.getZ()+.5+observedDir.getStepZ()*.5);
        BlockHitResult observed=new BlockHitResult(loc,observedDir,support,false);
        var r=StateAwarePlacementRuntime.place(level,p,target,BlockStateSpec.parse(state),observed);
        if(!r.placed()||!r.reason().equals("state_aware_placed")) throw new AssertionError(label+" failed target="+target.toShortString()+" result="+r);
        // Runtime already confirmed state immediately after set; record actual server state now.
        var actual=level.getBlockState(target); log(label+" target="+target.toShortString()+" state="+BuiltInRegistries.BLOCK.getKey(actual.getBlock())+" reason="+r.reason());
    }
    private static void log(String s){System.out.println("[gametest][fixturestates] "+s);}
}
