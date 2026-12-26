package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.*;

/** Construction-stage summary of a real extracted GroveManDan plot; all counts come from the loaded blueprint. */
public final class GrovePlotPlan {
    public record Summary(int width,int height,int length,int nonAir,Map<String,Integer> categories,List<String> stages){ }
    public static Summary summarize(SchematicLoader.Schematic s) {
        if(s==null||s.blocks()==null) return new Summary(0,0,0,0,Map.of(),List.of());
        Map<String,Integer> c=new TreeMap<>();
        for(var b:s.blocks()){
            String base=b.blockId().contains("[")?b.blockId().substring(0,b.blockId().indexOf('[')):b.blockId();
            String key=switch(base){
                case "minecraft:dirt" -> b.y()<=2?"foundation_dirt":"interlayer_dirt";
                case "minecraft:soul_sand" -> "interlayer_soul_sand";
                case "minecraft:farmland" -> "hydrated_farmland";
                case "minecraft:wheat" -> "wheat_crops";
                case "minecraft:water" -> "water";
                case "minecraft:glass" -> "glass_roof";
                case "minecraft:ladder" -> "ladders";
                case "minecraft:oak_button" -> "oak_buttons";
                case "minecraft:oak_fence_gate" -> "oak_fence_gates";
                case "minecraft:player_head","minecraft:player_wall_head" -> "player_heads";
                default -> "other:"+base;
            };
            c.merge(key,1,Integer::sum);
        }
        List<String> stages=List.of("foundation_dirt y0-2","mixed soil/soulsand/water floor y3","lower hydrated farmland+water y4","lower wheat crop y5","interlayer dirt/soulsand/ladders y6","upper hydrated farmland+water y7","upper wheat crop y8","glass roof y9","fixtures buttons/fence gates/heads");
        return new Summary(s.width(),s.height(),s.length(),s.blocks().size(),Collections.unmodifiableMap(c),stages);
    }
}
