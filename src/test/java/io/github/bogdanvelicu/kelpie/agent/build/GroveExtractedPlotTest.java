package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class GroveExtractedPlotTest {
    @Test void extractedRealWheatPlotLoadsWithFullBlockStates() throws Exception {
        Path f=Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/blueprints/grove-wheat-farm.schem");
        Assumptions.assumeTrue(Files.isRegularFile(f),"extracted Grove plot absent");
        var r=SchematicLoader.load(f); assertTrue(r.ok(),r.reason()); var s=r.schematic();
        assertEquals(94,s.width()); assertEquals(10,s.height()); assertEquals(93,s.length()); assertEquals(80236,s.blocks().size());
        Map<String,Integer> c=new HashMap<>(); for(var b:s.blocks())c.merge(b.blockId(),1,Integer::sum);
        assertEquals(39194,c.get("minecraft:dirt")); assertEquals(11857,c.get("minecraft:farmland[moisture=7]")); assertEquals(10834,c.get("minecraft:wheat[age=7]"));
        assertEquals(8742,c.get("minecraft:glass")); assertEquals(3779,c.get("minecraft:water[level=0]")); assertEquals(2789,c.get("minecraft:soul_sand"));
        assertEquals(1291,c.get("minecraft:ladder[facing=north,waterlogged=false]")); assertEquals(1271,c.get("minecraft:oak_button[face=ceiling,facing=north,powered=false]"));
        assertEquals(20,c.size());
    }
}
