package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class GardenSchematicAnalyzerTest {
    @Test void splitsTwoSeparatedFarmsIgnoresTerrainAndReportsLayersAndHints() {
        List<SchematicLoader.Entry> b = new ArrayList<>();
        for(int x=0;x<=10;x++) for(int z=0;z<=2;z++) b.add(new SchematicLoader.Entry(x,0,z,"minecraft:grass_block"));
        // farm A
        b.add(new SchematicLoader.Entry(0,1,0,"minecraft:soul_sand")); b.add(new SchematicLoader.Entry(1,1,0,"minecraft:water[level=0]")); b.add(new SchematicLoader.Entry(2,1,0,"minecraft:farmland[moisture=7]"));
        b.add(new SchematicLoader.Entry(2,2,0,"minecraft:wheat[age=0]")); b.add(new SchematicLoader.Entry(0,2,0,"minecraft:iron_trapdoor[half=top]"));
        // farm B, separated by empty x=4,5 columns
        b.add(new SchematicLoader.Entry(7,1,1,"minecraft:soul_sand")); b.add(new SchematicLoader.Entry(8,1,1,"minecraft:water[level=0]")); b.add(new SchematicLoader.Entry(9,1,1,"minecraft:farmland[moisture=7]"));
        b.add(new SchematicLoader.Entry(9,2,1,"minecraft:carrots[age=0]"));
        var s = new SchematicLoader.Schematic(11,3,3,b);
        var a = GardenSchematicAnalyzer.analyze(s,0);
        assertEquals(2,a.farms().size()); assertEquals("signature_xz_components_above_terrain",a.note()); assertEquals(33,a.ignoredTerrainVoxels());
        var fa=a.farms().get(0); var fb=a.farms().get(1);
        assertEquals(0,fa.minX()); assertEquals(2,fa.maxX()); assertEquals(1,fa.minY()); assertEquals(2,fa.maxY()); assertEquals(1,fa.length());
        assertEquals(5,fa.voxelCount()); assertEquals(2,fa.layers().size());
        assertTrue(fa.palette().containsKey("minecraft:iron_trapdoor[half=top]")); assertTrue(fa.constructionHints().stream().anyMatch(h->h.contains("water line")));
        assertEquals(7,fb.minX()); assertEquals(9,fb.maxX()); assertEquals(4,fb.voxelCount()); assertTrue(fb.palette().containsKey("minecraft:carrots[age=0]"));
    }
    @Test void noSignatureFailsClosedAndEmptyInputHandled() {
        var onlyGround=new SchematicLoader.Schematic(2,2,2,List.of(new SchematicLoader.Entry(0,0,0,"minecraft:grass_block")));
        var a=GardenSchematicAnalyzer.analyze(onlyGround,0); assertTrue(a.farms().isEmpty()); assertEquals("no_farm_signature_blocks_above_terrain",a.note());
        assertTrue(GardenSchematicAnalyzer.analyze(null,0).farms().isEmpty());
    }
}
