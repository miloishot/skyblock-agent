package io.github.bogdanvelicu.kelpie.agent.build;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Bounded reader for trusted Litematica schematics. Equivalent to Litematica's GUI "Save Schematic from Area". */
public final class LitematicaLoader {
    public static final int MAX_FILE_BYTES = 64 * 1024 * 1024, MAX_SIDE = 512, MAX_VOLUME = 8_000_000, MAX_NON_AIR = 2_500_000;
    private LitematicaLoader() { }
    public static SchematicLoader.Loaded load(Path file) {
        try {
            if (file == null || !Files.isRegularFile(file)) return bad("file_not_found");
            long size = Files.size(file); if (size <= 0 || size > MAX_FILE_BYTES) return bad("file_size_out_of_bounds");
            try (DataInputStream in = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(Files.readAllBytes(file))))) {
                if (in.readUnsignedByte() != 10) return bad("root_must_be_compound"); readString(in);
                Object root = payload(in, 10, 0); if (!(root instanceof Map<?,?> rm) || !(rm.get("Regions") instanceof Map<?,?> regions)) return bad("missing_regions");
                if (regions.isEmpty() || regions.size() > 64) return bad("regions_count_out_of_bounds");
                List<Region> parsed = new ArrayList<>(); int minX=Integer.MAX_VALUE,minY=Integer.MAX_VALUE,minZ=Integer.MAX_VALUE,maxX=Integer.MIN_VALUE,maxY=Integer.MIN_VALUE,maxZ=Integer.MIN_VALUE;
                for (Object ro : regions.values()) {
                    if (!(ro instanceof Map<?,?> r)) return bad("invalid_region");
                    int px=vec(r.get("Position"),"x"), py=vec(r.get("Position"),"y"), pz=vec(r.get("Position"),"z");
                    int sx=vec(r.get("Size"),"x"), sy=vec(r.get("Size"),"y"), sz=vec(r.get("Size"),"z");
                    // Litematica permits inverted selections: a negative Size component extends toward negative
                    // coordinates from Position. Normalise that corner to the minimum coordinate and use abs size.
                    if(sx<0){px+=sx+1;sx=-sx;} if(sy<0){py+=sy+1;sy=-sy;} if(sz<0){pz+=sz+1;sz=-sz;}
                    if (sx<1||sy<1||sz<1||sx>MAX_SIDE||sy>MAX_SIDE||sz>MAX_SIDE||(long)sx*sy*sz>MAX_VOLUME) return bad("region_dimensions_out_of_bounds:"+sx+"x"+sy+"x"+sz+"@"+px+","+py+","+pz);
                    if (!(r.get("BlockStatePalette") instanceof List<?> pal) || !(r.get("BlockStates") instanceof long[] packed)) return bad("missing_palette_or_block_states");
                    if (pal.isEmpty() || pal.size() > 4096) return bad("palette_size_out_of_bounds");
                    List<String> palette = new ArrayList<>(); for (Object pe : pal) { if (!(pe instanceof Map<?,?> pm) || !(pm.get("Name") instanceof String name)) return bad("invalid_palette_entry"); palette.add(state(name, pm.get("Properties"))); }
                    int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(palette.size() - 1)); int n=sx*sy*sz;
                    if ((long)n*bits > packed.length*64L + 64) return bad("block_state_array_too_short");
                    parsed.add(new Region(px,py,pz,sx,sy,sz,palette,bits,packed));
                    minX=Math.min(minX,px); minY=Math.min(minY,py); minZ=Math.min(minZ,pz); maxX=Math.max(maxX,px+sx-1); maxY=Math.max(maxY,py+sy-1); maxZ=Math.max(maxZ,pz+sz-1);
                }
                int w=maxX-minX+1,h=maxY-minY+1,l=maxZ-minZ+1; if(w<1||h<1||l<1||w>MAX_SIDE||h>MAX_SIDE||l>MAX_SIDE||(long)w*h*l>MAX_VOLUME) return bad("combined_dimensions_out_of_bounds");
                List<SchematicLoader.Entry> entries = new ArrayList<>();
                for (Region r : parsed) for (int y=0;y<r.sy;y++) for (int z=0;z<r.sz;z++) for (int x=0;x<r.sx;x++) {
                    int id = unpack(r.packed,r.bits,y*r.sz*r.sx+z*r.sx+x,r.palette.size()); if (id<0) return bad("invalid_block_state_index");
                    String name=r.palette.get(id); if(name.equals("minecraft:air")||name.equals("minecraft:cave_air")||name.equals("minecraft:void_air")) continue;
                    entries.add(new SchematicLoader.Entry(r.px+x-minX,r.py+y-minY,r.pz+z-minZ,name)); if(entries.size()>MAX_NON_AIR) return bad("too_many_non_air_blocks");
                }
                return new SchematicLoader.Loaded(true,new SchematicLoader.Schematic(w,h,l,List.copyOf(entries)),"loaded_litematica");
            }
        } catch(IOException|RuntimeException e){ return bad("corrupt_or_unsupported_litematica:"+e.getClass().getSimpleName()); }
    }
    private record Region(int px,int py,int pz,int sx,int sy,int sz,List<String> palette,int bits,long[] packed){}
    private static SchematicLoader.Loaded bad(String why){ return new SchematicLoader.Loaded(false,null,why); }
    private static int vec(Object o,String k){
        if(!(o instanceof Map<?,?> m)) return -1;
        // Current Litematica writes Position/Size components as lowercase x/y/z; some older fixtures/tools used Dx/Dy/Dz.
        Object v=m.get(k); if(!(v instanceof Number)) v=m.get("D"+k);
        return v instanceof Number n ? n.intValue() : -1;
    }
    private static String state(String name,Object props){ if(!(props instanceof Map<?,?> pm)||pm.isEmpty()) return name; List<String> parts=new ArrayList<>(); for(var e:pm.entrySet()) parts.add(e.getKey()+"="+e.getValue()); Collections.sort(parts); return name+"["+String.join(",",parts)+"]"; }
    private static int unpack(long[] d,int bits,int index,int paletteSize){
        long bit=(long)index*bits; int wi=(int)(bit>>>6), off=(int)(bit&63); if(wi>=d.length) return -1;
        long mask=bits==64?-1L:(1L<<bits)-1, v=d[wi]>>>off; if(off+bits>64){ if(wi+1>=d.length) return -1; v|=d[wi+1]<<(64-off); } v&=mask; return v<paletteSize?(int)v:-1;
    }
    private static String readString(DataInputStream in)throws IOException{int n=in.readUnsignedShort();if(n>32767)throw new IOException("string too long");byte[]b=in.readNBytes(n);if(b.length!=n)throw new IOException("truncated");return new String(b,StandardCharsets.UTF_8);}
    private static Object payload(DataInputStream in,int t,int depth)throws IOException{
        if(depth>48)throw new IOException("nbt too deep");
        return switch(t){
            case 1->in.readByte();case 2->in.readShort();case 3->in.readInt();case 4->in.readLong();case 5->in.readFloat();case 6->in.readDouble();
            case 7->{int n=bounded(in.readInt(),MAX_FILE_BYTES);byte[]b=in.readNBytes(n);if(b.length!=n)throw new IOException("truncated");yield b;}
            case 8->readString(in);
            case 9->{int et=in.readUnsignedByte(),n=bounded(in.readInt(),MAX_VOLUME);List<Object>a=new ArrayList<>(Math.min(n,4096));for(int i=0;i<n;i++)a.add(payload(in,et,depth+1));yield a;}
            case 10->{Map<String,Object>m=new LinkedHashMap<>();for(int k=0;k<=4096;k++){int tt=in.readUnsignedByte();if(tt==0)yield m;if(k==4096)throw new IOException("too many entries");String name=readString(in);m.put(name,payload(in,tt,depth+1));}yield m;}
            case 11->{int n=bounded(in.readInt(),MAX_VOLUME);int[]a=new int[n];for(int i=0;i<n;i++)a[i]=in.readInt();yield a;}
            case 12->{int n=bounded(in.readInt(),MAX_VOLUME);long[]a=new long[n];for(int i=0;i<n;i++)a[i]=in.readLong();yield a;}
            default->throw new IOException("unsupported tag "+t);
        };
    }
    private static int bounded(int n,int max)throws IOException{if(n<0||n>max)throw new IOException("length out of bounds");return n;}
}
