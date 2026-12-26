package io.github.bogdanvelicu.kelpie.agent.build;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import java.util.*;

/** Captures actual server block states of a Grove plot footprint for GroveBlueprintDiff final verification. */
public final class MinecraftGroveSnapshot {
    private MinecraftGroveSnapshot(){ }
    public static Map<String,String> capture(ServerLevel level,int originX,int originY,int originZ,int width,int height,int length) {
        Map<String,String> out=new HashMap<>();
        for(int y=0;y<height;y++)for(int z=0;z<length;z++)for(int x=0;x<width;x++){
            BlockPos pos=new BlockPos(originX+x,originY+y,originZ+z); BlockState state=level.getBlockState(pos);
            if(state.isAir())continue;
            Map<String,String> props=new TreeMap<>();
            for(Property<?> p:state.getBlock().getStateDefinition().getProperties()) props.put(p.getName(),String.valueOf(state.getValue(p)).toLowerCase(Locale.ROOT));
            String id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
            out.put(x+","+y+","+z,new BlockStateSpec(id,props).canonical());
        }
        return out;
    }
    public static GroveBlueprintDiff.Report verify(ServerLevel level,int originX,int originY,int originZ,SchematicLoader.Schematic blueprint){
        return GroveBlueprintDiff.compare(blueprint,blueprint.width(),blueprint.height(),blueprint.length(),capture(level,originX,originY,originZ,blueprint.width(),blueprint.height(),blueprint.length()));
    }
}
