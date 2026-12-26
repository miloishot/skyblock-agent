package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import java.io.*;
import java.nio.file.*;
import java.util.zip.GZIPOutputStream;
import static org.junit.jupiter.api.Assertions.*;

class LitematicaLoaderTest {
    @Test void readsPalettePackedLongsAndNegativeRegionOffset() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream o = new DataOutputStream(new GZIPOutputStream(bytes))) {
            o.writeByte(10); o.writeUTF("");
            o.writeByte(10); o.writeUTF("Regions");
            region(o,"a",0,0,0,3,2,1,new long[]{17},2);
            region(o,"b",-1,0,0,1,1,1,new long[]{1},2);
            o.writeByte(0); // Regions
            o.writeByte(0); // root
        }
        Path f=Files.createTempFile("ruler-litematica",".litematic"); Files.write(f,bytes.toByteArray());
        var r=LitematicaLoader.load(f); assertTrue(r.ok(),r.reason()); var s=r.schematic();
        assertEquals(4,s.width()); assertEquals(2,s.height()); assertEquals(1,s.length());
        assertEquals(3,s.blocks().size());
        assertTrue(s.blocks().contains(new SchematicLoader.Entry(1,0,0,"minecraft:dirt")));
        assertTrue(s.blocks().contains(new SchematicLoader.Entry(3,0,0,"minecraft:dirt")));
        assertTrue(s.blocks().contains(new SchematicLoader.Entry(0,0,0,"minecraft:dirt")));
        Files.deleteIfExists(f);
    }
    private static void region(DataOutputStream o,String name,int x,int y,int z,int sx,int sy,int sz,long[] states,int bits)throws IOException{
        named(o,10,name);
        named(o,10,"Position"); named(o,3,"Dx");o.writeInt(x);named(o,3,"Dy");o.writeInt(y);named(o,3,"Dz");o.writeInt(z);o.writeByte(0);
        named(o,10,"Size"); named(o,3,"Dx");o.writeInt(sx);named(o,3,"Dy");o.writeInt(sy);named(o,3,"Dz");o.writeInt(sz);o.writeByte(0);
        named(o,9,"BlockStatePalette");
        o.writeByte(10);o.writeInt(2);
        named(o,8,"Name");o.writeUTF("minecraft:air");o.writeByte(0);
        named(o,8,"Name");o.writeUTF("minecraft:dirt");o.writeByte(0);
        named(o,12,"BlockStates");o.writeInt(states.length);for(long v:states)o.writeLong(v);
        o.writeByte(0);
    }
    private static void named(DataOutputStream o,int type,String name)throws IOException{o.writeByte(type);o.writeUTF(name);}
}
