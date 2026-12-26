package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import static org.junit.jupiter.api.Assertions.*;

class SchematicLoaderTest {
    private static void str(DataOutputStream o,String s)throws IOException{o.writeUTF(s);}
    private static void named(DataOutputStream o,int type,String name)throws IOException{o.writeByte(type);str(o,name);}
    private static void writeFixture(Path file, boolean gzip)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(DataOutputStream o=new DataOutputStream(gzip?new GZIPOutputStream(bytes):bytes)){
            o.writeByte(10);str(o,"");
            named(o,10,"Schematic");named(o,3,"Width");o.writeInt(2);named(o,3,"Height");o.writeInt(1);named(o,3,"Length");o.writeInt(2);
            named(o,10,"Palette");
            named(o,3,"minecraft:air");o.writeInt(0);named(o,3,"minecraft:dirt");o.writeInt(1);named(o,3,"minecraft:stone");o.writeInt(2);
            o.writeByte(0);
            byte[] data={1,0,2,1}; // x0z0 dirt, x1z0 air, x0z1 stone, x1z1 dirt
            named(o,7,"BlockData");o.writeInt(data.length);o.write(data);
            o.writeByte(0); // end schematic
            o.writeByte(0); // end root
        }
        Files.write(file,bytes.toByteArray());
    }
    @Test
    void parsesSpongePaletteAndBlockDataOrderAndConvertsAllowedTargets(@TempDir Path dir)throws Exception{
        Path f=dir.resolve("tiny.schem");writeFixture(f,true);
        SchematicLoader.Loaded l=SchematicLoader.load(f); assertTrue(l.ok(),l.reason());
        assertEquals(2,l.schematic().width());assertEquals(1,l.schematic().height());assertEquals(2,l.schematic().length());
        assertEquals(List.of(new SchematicLoader.Entry(0,0,0,"minecraft:dirt"),new SchematicLoader.Entry(0,0,1,"minecraft:stone"),new SchematicLoader.Entry(1,0,1,"minecraft:dirt")),l.schematic().blocks());
        SchematicLoader.Targets t=SchematicLoader.toTargets(l.schematic(),100,64,-5,Set.of("minecraft:dirt","minecraft:stone"));
        assertTrue(t.ok(),t.reason());assertEquals(3,t.targets().size());
        assertEquals(new BuildPlanner.Target(100,64,-5,"minecraft:dirt",0),t.targets().get(0));
        assertEquals(new BuildPlanner.Target(101,64,-4,"minecraft:dirt",0),t.targets().get(2));
    }
    @Test
    void unsupportedBlocksMissingFilesGarbageAndUncompressedInputFailClosed(@TempDir Path dir)throws Exception{
        Path f=dir.resolve("tiny.schem");writeFixture(f,true);
        var l=SchematicLoader.load(f); assertTrue(l.ok());
        var bad=SchematicLoader.toTargets(l.schematic(),0,0,0,Set.of("minecraft:dirt")); assertFalse(bad.ok()); assertTrue(bad.reason().contains("unsupported_block:minecraft:stone"));
        assertFalse(SchematicLoader.load(dir.resolve("missing.schem")).ok());
        Path garbage=dir.resolve("bad.schem"); Files.writeString(garbage,"not nbt"); assertFalse(SchematicLoader.load(garbage).ok());
        Path raw=dir.resolve("raw.schem"); writeFixture(raw,false); assertFalse(SchematicLoader.load(raw).ok());
        assertFalse(SchematicLoader.toTargets(null,0,0,0,Set.of("minecraft:dirt")).ok());
    }
}
