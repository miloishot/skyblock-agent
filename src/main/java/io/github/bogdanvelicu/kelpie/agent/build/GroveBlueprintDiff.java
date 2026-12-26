package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.*;

/** Server-authoritative final-state comparison helper against the extracted real Grove blueprint. */
public final class GroveBlueprintDiff {
    public record Mismatch(int x,int y,int z,String expected,String actual) { }
    public record Report(boolean exact, int footprintCells, int nonAirExpected, int mismatches, int missing, int extra, List<Mismatch> first) {
        public Report { first=List.copyOf(first); }
    }
    private GroveBlueprintDiff(){ }
    /** Actual map is keyed by local coordinate string "x,y,z" and holds canonical block state strings; air is absent. */
    public static Report compare(SchematicLoader.Schematic blueprint,int width,int height,int length,Map<String,String> actual) {
        if(blueprint==null||actual==null) return new Report(false,0,0,0,0,0,List.of());
        Map<String,String> expected=new HashMap<>();
        for(var b:blueprint.blocks()) expected.put(b.x()+","+b.y()+","+b.z(),b.blockId());
        int total=width*height*length, mismatch=0,missing=0,extra=0; List<Mismatch> first=new ArrayList<>();
        for(int y=0;y<height;y++)for(int z=0;z<length;z++)for(int x=0;x<width;x++){
            String key=x+","+y+","+z; String e=expected.get(key), a=actual.get(key);
            if(e==null&&a==null) continue;
            if(e!=null&&a==null) missing++; else if(e==null) extra++;
            if(!Objects.equals(e,a)){mismatch++;if(first.size()<32)first.add(new Mismatch(x,y,z,e==null?"minecraft:air":e,a==null?"minecraft:air":a));}
        }
        return new Report(mismatch==0,total,expected.size(),mismatch,missing,extra,first);
    }
    public static Map<String,String> worldMap(SchematicLoader.Schematic actual) {
        Map<String,String> m=new HashMap<>(); for(var b:actual.blocks()) m.put(b.x()+","+b.y()+","+b.z(),b.blockId()); return m;
    }
}
