package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.*;

/** Parsed Minecraft block-state key from a trusted schematic palette: minecraft:oak_button[face=ceiling,...]. */
public record BlockStateSpec(String id, Map<String,String> properties) {
    public BlockStateSpec { properties = Collections.unmodifiableMap(new TreeMap<>(properties)); }
    public static BlockStateSpec parse(String key) {
        if(key==null||key.isBlank()) throw new IllegalArgumentException("empty block state");
        int open=key.indexOf('['); if(open<0) return new BlockStateSpec(key,Map.of());
        if(!key.endsWith("]")) throw new IllegalArgumentException("unterminated properties: "+key);
        String id=key.substring(0,open); Map<String,String> p=new TreeMap<>();
        String body=key.substring(open+1,key.length()-1); if(body.isBlank()) return new BlockStateSpec(id,p);
        for(String part:body.split(",")){ String[] kv=part.split("=",2); if(kv.length!=2||kv[0].isBlank()||kv[1].isBlank()) throw new IllegalArgumentException("bad property: "+part); if(p.put(kv[0],kv[1])!=null) throw new IllegalArgumentException("duplicate property: "+kv[0]); }
        return new BlockStateSpec(id,p);
    }
    public String canonical(){ if(properties.isEmpty())return id; StringBuilder b=new StringBuilder(id).append('['); boolean first=true; for(var e:properties.entrySet()){if(!first)b.append(',');first=false;b.append(e.getKey()).append('=').append(e.getValue());}return b.append(']').toString(); }
}
