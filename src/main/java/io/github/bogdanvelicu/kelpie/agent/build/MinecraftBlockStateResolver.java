package io.github.bogdanvelicu.kelpie.agent.build;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Resolve a full schematic BlockStateSpec against Minecraft's real block-state definitions. */
public final class MinecraftBlockStateResolver {
    private MinecraftBlockStateResolver() { }
    public static BlockState resolve(BlockStateSpec spec) {
        if(spec==null) throw new IllegalArgumentException("missing block state spec");
        Block block=null;
        for(Block candidate:BuiltInRegistries.BLOCK) {
            if(BuiltInRegistries.BLOCK.getKey(candidate).toString().equals(spec.id())) { block=candidate; break; }
        }
        if(block==null) throw new IllegalArgumentException("unknown block: "+spec.id());
        BlockState state=block.defaultBlockState();
        for(var entry:spec.properties().entrySet()) state=apply(state,entry.getKey(),entry.getValue());
        return state;
    }
    @SuppressWarnings({"rawtypes","unchecked"})
    private static BlockState apply(BlockState state,String name,String value) {
        Property property=state.getBlock().getStateDefinition().getProperty(name);
        if(property==null) throw new IllegalArgumentException("unknown property "+name+" for "+BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        Object found=property.getValue(value).orElse(null);
        if(found==null) throw new IllegalArgumentException("invalid value "+value+" for "+name);
        Comparable parsed=(Comparable)found;
        return state.setValue(property,parsed);
    }
}
