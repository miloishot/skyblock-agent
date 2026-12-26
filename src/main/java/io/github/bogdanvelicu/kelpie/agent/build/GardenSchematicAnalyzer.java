package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.*;

/** First-pass plot/farm categorizer for a trusted whole-Garden scan. Pure analysis; never places blocks. */
public final class GardenSchematicAnalyzer {
    private static final Set<String> SIGNATURE = Set.of("minecraft:soul_sand", "minecraft:farmland", "minecraft:wheat",
            "minecraft:carrots", "minecraft:potatoes", "minecraft:nether_wart", "minecraft:water", "minecraft:iron_trapdoor",
            "minecraft:oak_stairs", "minecraft:quartz_block", "minecraft:infested_stone");
    public record Layer(int y, Map<String,Integer> counts) { }
    public record FarmRegion(String id, int minX,int minY,int minZ,int maxX,int maxY,int maxZ, int voxelCount,
                             Map<String,Integer> palette, List<Layer> layers, List<String> constructionHints) {
        public int width() { return maxX-minX+1; } public int height() { return maxY-minY+1; } public int length() { return maxZ-minZ+1; }
    }
    public record Analysis(List<FarmRegion> farms, int signatureVoxels, int ignoredTerrainVoxels, String note) { }
    private static final class DSU { int[] p; DSU(int n){p=new int[n];for(int i=0;i<n;i++)p[i]=i;} int find(int a){while(p[a]!=a){p[a]=p[p[a]];a=p[a];}return a;} void union(int a,int b){a=find(a);b=find(b);if(a!=b)p[b]=a;} }
    private GardenSchematicAnalyzer() { }
    public static boolean isFarmSignature(String id) { return SIGNATURE.contains(base(id)); }
    private static String base(String state) { int i=state.indexOf('['); return i<0?state:state.substring(0,i); }
    /**
     * @param terrainFloorY blocks at or below this local Y are treated as natural plot ground; pass Integer.MIN_VALUE to keep all.
     * Signature voxels are Soul Sand, farmland/crops, water, trapdoors, stairs and quartz/permanent blocks above terrain.
     * Horizontally 8-connected signature columns form one farm; nearby farms separated by at least one empty XZ cell stay separate.
     */
    public static Analysis analyze(SchematicLoader.Schematic s, int terrainFloorY) {
        if(s==null||s.blocks()==null||s.blocks().isEmpty()) return new Analysis(List.of(),0,0,"empty_or_missing_schematic");
        int n=s.blocks().size(); DSU dsu=new DSU(n); List<Integer> sig=new ArrayList<>(); int ignored=0;
        Map<Long,List<Integer>> columns=new HashMap<>();
        for(int i=0;i<n;i++){ var b=s.blocks().get(i); if(b.y()<=terrainFloorY){ignored++;continue;} if(!isFarmSignature(b.blockId()))continue; sig.add(i); columns.computeIfAbsent(key(b.x(),b.z()),k->new ArrayList<>()).add(i); }
        if(sig.isEmpty()) return new Analysis(List.of(),0,ignored,"no_farm_signature_blocks_above_terrain");
        for(int i:sig){ var b=s.blocks().get(i); for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){ if(dx==0&&dz==0)continue; var near=columns.get(key(b.x()+dx,b.z()+dz)); if(near!=null) for(int j:near) dsu.union(i,j); } }
        Map<Integer,List<Integer>> groups=new LinkedHashMap<>();
        for(int i:sig) groups.computeIfAbsent(dsu.find(i),k->new ArrayList<>()).add(i);
        List<FarmRegion> farms=new ArrayList<>(); int serial=1;
        List<Map.Entry<Integer,List<Integer>>> ordered=new ArrayList<>(groups.entrySet());
        ordered.sort((left, right) -> {
            var lb = s.blocks().get(left.getValue().get(0)); var rb = s.blocks().get(right.getValue().get(0));
            return lb.z() != rb.z() ? Integer.compare(lb.z(), rb.z()) : Integer.compare(lb.x(), rb.x());
        });
        for(var e:ordered){
            int minX=Integer.MAX_VALUE,minY=Integer.MAX_VALUE,minZ=Integer.MAX_VALUE,maxX=Integer.MIN_VALUE,maxY=Integer.MIN_VALUE,maxZ=Integer.MIN_VALUE;
            for(int i:e.getValue()){var b=s.blocks().get(i);minX=Math.min(minX,b.x());maxX=Math.max(maxX,b.x());minY=Math.min(minY,b.y());maxY=Math.max(maxY,b.y());minZ=Math.min(minZ,b.z());maxZ=Math.max(maxZ,b.z());}
            Map<String,Integer> palette=new TreeMap<>(); Map<Integer,Map<String,Integer>> byY=new TreeMap<>(); int count=0;
            for(var b:s.blocks()){ if(b.y()<=terrainFloorY||b.x()<minX||b.x()>maxX||b.z()<minZ||b.z()>maxZ)continue; palette.merge(b.blockId(),1,Integer::sum); byY.computeIfAbsent(b.y(),k->new TreeMap<>()).merge(b.blockId(),1,Integer::sum); count++; minY=Math.min(minY,b.y());maxY=Math.max(maxY,b.y()); }
            List<Layer> layers=new ArrayList<>(); for(var le:byY.entrySet()) layers.add(new Layer(le.getKey(),Collections.unmodifiableMap(new LinkedHashMap<>(le.getValue()))));
            List<String> hints=new ArrayList<>(); hints.add("region bounds "+(maxX-minX+1)+"x"+(maxY-minY+1)+"x"+(maxZ-minZ+1)+"; inspect each Y layer before choosing seed direction");
            for(var layer:layers){ boolean w=layer.counts().keySet().stream().anyMatch(k->base(k).equals("minecraft:water")); boolean soil=layer.counts().keySet().stream().anyMatch(k->base(k).equals("minecraft:soul_sand")||base(k).equals("minecraft:farmland")); if(w||soil) hints.add("layer y="+layer.y()+": "+layer.counts()+(w?" [water line -> containment/Prismapump stage]":"")+(soil?" [till/seed stage]":"")); }
            farms.add(new FarmRegion("farm-"+serial++,minX,minY,minZ,maxX,maxY,maxZ,count,Collections.unmodifiableMap(palette),List.copyOf(layers),List.copyOf(hints)));
        }
        return new Analysis(List.copyOf(farms),sig.size(),ignored,"signature_xz_components_above_terrain");
    }
    private static long key(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
}
