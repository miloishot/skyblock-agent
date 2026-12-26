package io.github.bogdanvelicu.kelpie.gametest;

import io.github.bogdanvelicu.kelpie.agent.build.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import java.nio.file.*;
import java.util.*;

/** Live Minecraft registry validation: every full block state in the real extracted blueprint resolves correctly. */
public class BlockStateResolverGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext c){
        if(Suites.skip("stateruntime")) return;
        Path f=Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/blueprints/grove-wheat-farm.schem");
            var r=SchematicLoader.load(f); check(r.ok(),"blueprint load failed: "+r.reason());
            Map<String,BlockStateSpec> unique=new TreeMap<>();
            for(var b:r.schematic().blocks()){var spec=BlockStateSpec.parse(b.blockId());unique.putIfAbsent(spec.canonical(),spec);}
            for(var spec:unique.values()){
                BlockState state=c.computeOnClient(mc->MinecraftBlockStateResolver.resolve(spec));
                Map<String,String> actual=new TreeMap<>();
                for(Property<?> p:state.getBlock().getStateDefinition().getProperties()) actual.put(p.getName(),String.valueOf(state.getValue(p)).toLowerCase(Locale.ROOT));
                check(actual.equals(spec.properties()),"resolved state mismatch "+spec.canonical()+" actual="+actual);
                log("resolved "+spec.canonical()+" -> registry="+BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            }
            log("PASS state-aware resolver: "+unique.size()+" unique non-Air states from real Grove blueprint resolved against live Minecraft registry; includes "+unique.keySet().stream().filter(k->k.contains("oak_button")||k.contains("ladder")||k.contains("fence_gate")||k.contains("player_")).count()+" fixture/orientation states");
            check(unique.size()==20,"expected20 unique nonair states");
    }
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);} private static void log(String s){System.out.println("[gametest][stateruntime] "+s);}
}
