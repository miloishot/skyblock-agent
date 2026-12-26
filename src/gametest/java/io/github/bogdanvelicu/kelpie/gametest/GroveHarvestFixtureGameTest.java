package io.github.bogdanvelicu.kelpie.gametest;

import io.github.bogdanvelicu.kelpie.agent.build.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.nio.file.*;
import java.util.*;

/** Server-side fixture simulation of the Replenish harvest cycle over the real reconstructed Grove wheat farm.
 * It applies model outcomes directly; NOT live player tool/movement validation. */
public class GroveHarvestFixtureGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext c){
        if(Suites.skip("groveharvestfixture")) return;
        Path f=Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/blueprints/grove-wheat-farm.schem");
        var loaded=SchematicLoader.load(f); check(loaded.ok(),"blueprint load failed "+loaded.reason()); var blueprint=loaded.schematic();
        try(TestSingleplayerContext world=c.worldBuilder().create()){
            world.getConnection().waitForChunksRender();
            int[] p=c.computeOnClient(mc->new int[]{mc.player.getBlockX(),mc.player.getBlockY(),mc.player.getBlockZ()}); int ox=p[0]+8,oy=p[1],oz=p[2];
            List<GroveBuildPlan.Cell> crops=new ArrayList<>();
            for(var st:GroveBuildPlan.fromSchematic(blueprint,ox,oy,oz))for(var cell:st.cells())if(cell.state().id().equals("minecraft:wheat")&&"7".equals(cell.state().properties().get("age")))crops.add(cell);
            check(crops.size()==10834,"expected10834 mature wheat blueprint cells got "+crops.size());
            // Sweep in stage/Y then Z then X work-list order; this is a fixture order, not yet a verified player route.
            crops.sort(Comparator.comparingInt(GroveBuildPlan.Cell::y).thenComparingInt(GroveBuildPlan.Cell::z).thenComparingInt(GroveBuildPlan.Cell::x));
            int[] summary=new int[2];
            world.getServer().runOnServer(s->{
                var level=s.overworld(); var built=GroveStagedBuildHarness.executeBulkFixture(level,blueprint,ox,oy,oz);
                check(built.finalDiff().exact(),"farm fixture build not exact before harvest");
                int seeds=crops.size(), replanted=0; BlockState age0=MinecraftBlockStateResolver.resolve(BlockStateSpec.parse("minecraft:wheat[age=0]"));
                for(var cell:crops){var r=ReplenishHarvestModel.harvest(ReplenishHarvestModel.Crop.WHEAT,7,seeds,true);if(!r.brokeCrop()||!r.replanted()||r.newAge()!=0)throw new AssertionError("Replenish model failed at "+cell.x()+","+cell.y()+","+cell.z()+" result="+r);seeds=r.inventoryAfter();level.setBlock(new BlockPos(cell.x(),cell.y(),cell.z()),age0,2);replanted++;}
                int mature=0,young=0;
                for(var cell:crops){BlockState st=level.getBlockState(new BlockPos(cell.x(),cell.y(),cell.z()));int age=st.getValue(net.minecraft.world.level.block.CropBlock.AGE);if(age==0)young++;if(age==7)mature++;}
                summary[0]=replanted;summary[1]=seeds;
                log("HARVEST FIXTURE PASS: swept "+replanted+" mature wheat; model consumed replacement inventory "+crops.size()+" -> "+seeds+"; server states young age0="+young+" mature age7="+mature);
                check(replanted==10834&&seeds==0&&young==10834&&mature==0,"unexpected harvest/replant totals");
                log("SCOPE: direct server state application of model outcomes over real full blueprint; NOT live player tool break/Replenish enchant, NOT a verified movement route");
            });
        }
    }
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);} private static void log(String s){System.out.println("[gametest][groveharvestfixture] "+s);}
}
