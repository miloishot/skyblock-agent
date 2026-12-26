package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import static org.junit.jupiter.api.Assertions.*;

class StructuralFarmBlueprintTest {
    @Test void sixWandPassesBuildAllThreeDirtLayersWithoutTouchingStoneChannels() {
        StructuralFarmBlueprint farm = StructuralFarmBlueprint.compactDryPrototype(5, -60, 5);
        assertEquals(Map.of("minecraft:dirt", 27, "minecraft:stone", 6), farm.materialCounts());
        Map<String, String> world = new HashMap<>();
        for (var b : farm.blocks()) if (b.y() == farm.originY()) world.put(key(b.x(), b.y(), b.z()), b.id());
        assertEquals(15, world.size());
        assertEquals(9, world.values().stream().filter("minecraft:dirt"::equals).count());
        assertEquals(6, world.values().stream().filter("minecraft:stone"::equals).count());
        BuilderWandModel.World view = new BuilderWandModel.World() {
            public boolean sameType(int x, int y, int z, String id) { return id.equals(world.get(key(x, y, z))); }
            public boolean air(int x, int y, int z) { return !world.containsKey(key(x, y, z)); }
        };
        int storage = 32, fills = 0;
        for (var p : farm.extrusionPasses()) {
            var plan = BuilderWandModel.plan(p.blockId(), p.originX(), p.originY(), p.originZ(), BuilderWandModel.Face.TOP, 0, storage, view);
            assertTrue(plan.filled(), "pass refused: " + plan.reason());
            assertEquals(p.expectedFills(), plan.fills().size(), "each disconnected lane must fill exactly its own row");
            assertEquals(0, plan.inventoryUsed()); assertEquals(plan.fills().size(), plan.storageUsed());
            for (var t : plan.fills()) {
                assertNull(world.get(key(t.x(), t.y(), t.z())), "wand pass must only fill air");
                world.put(key(t.x(), t.y(), t.z()), p.blockId());
                fills++;
            }
            storage -= plan.storageUsed();
        }
        assertEquals(6, farm.extrusionPasses().size());
        assertEquals(18, fills); assertEquals(14, storage);
        assertEquals(33, world.size());
        for (var b : farm.blocks()) assertEquals(b.id(), world.get(key(b.x(), b.y(), b.z())), "final blueprint mismatch at " + b);
        // The Stone channels were never consumed/extended by a Dirt wand pass.
        assertEquals(6, world.values().stream().filter("minecraft:stone"::equals).count());
    }
    @Test void finalFarmSchematicLoadsToExactlyTheBlueprintBlocks() throws Exception {
        StructuralFarmBlueprint farm = StructuralFarmBlueprint.compactDryPrototype(5, -60, 5);
        int w = 5, h = 3, l = 3;
        byte[] data = new byte[w * h * l];
        int stone = 2;
        for (var b : farm.blocks()) data[(b.y() - farm.originY()) * l * w + (b.z() - farm.originZ()) * w + (b.x() - farm.originX())] = (byte) ("minecraft:stone".equals(b.id()) ? stone : 1);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream o = new DataOutputStream(new GZIPOutputStream(bytes))) {
            o.writeByte(10); o.writeUTF(""); named(o, 10, "Schematic");
            named(o, 3, "Width"); o.writeInt(w); named(o, 3, "Height"); o.writeInt(h); named(o, 3, "Length"); o.writeInt(l);
            named(o, 10, "Palette"); named(o, 3, "minecraft:air"); o.writeInt(0); named(o, 3, "minecraft:dirt"); o.writeInt(1); named(o, 3, "minecraft:stone"); o.writeInt(stone); o.writeByte(0);
            named(o, 7, "BlockData"); o.writeInt(data.length); o.write(data); o.writeByte(0); o.writeByte(0);
        }
        Path file = Files.createTempFile("kelpie-structural-farm", ".schem"); Files.write(file, bytes.toByteArray());
        var loaded = SchematicLoader.load(file); assertTrue(loaded.ok(), loaded.reason());
        var targets = SchematicLoader.toTargets(loaded.schematic(), farm.originX(), farm.originY(), farm.originZ(), Set.of("minecraft:dirt", "minecraft:stone"));
        assertTrue(targets.ok(), targets.reason()); assertEquals(33, targets.targets().size());
        Set<String> actual = new HashSet<>();
        for (var t : targets.targets()) actual.add(t.x() + "," + t.y() + "," + t.z() + "=" + t.blockId());
        for (var b : farm.blocks()) assertTrue(actual.contains(b.x() + "," + b.y() + "," + b.z() + "=" + b.id()), "schematic missing " + b);
        Files.deleteIfExists(file);
    }
    private static void named(DataOutputStream o, int type, String name) throws IOException { o.writeByte(type); o.writeUTF(name); }
    private static String key(int x, int y, int z) { return x + "," + y + "," + z; }
}
