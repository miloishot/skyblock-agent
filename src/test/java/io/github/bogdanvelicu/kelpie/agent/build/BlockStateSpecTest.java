package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BlockStateSpecTest {
    @Test void parsesEveryFullStateInRealGroveBlueprint(){
        Path f=Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/blueprints/grove-wheat-farm.schem");
        Assumptions.assumeTrue(Files.isRegularFile(f),"real extracted blueprint absent");
        var r=SchematicLoader.load(f); assertTrue(r.ok(),r.reason());
        Set<String> ids=new TreeSet<>(); int withProps=0;
        for(var b:r.schematic().blocks()){var s=BlockStateSpec.parse(b.blockId());ids.add(s.canonical());if(!s.properties().isEmpty())withProps++;}
        assertEquals(20,ids.size()); assertTrue(withProps>19000);
        var button=BlockStateSpec.parse("minecraft:oak_button[face=ceiling,facing=north,powered=false]");
        assertEquals("ceiling",button.properties().get("face")); assertEquals("north",button.properties().get("facing")); assertEquals("false",button.properties().get("powered"));
        var ladder=BlockStateSpec.parse("minecraft:ladder[facing=north,waterlogged=false]"); assertEquals("north",ladder.properties().get("facing"));
        assertThrows(IllegalArgumentException.class,()->BlockStateSpec.parse("minecraft:x[a=,b=1]"));
        assertThrows(IllegalArgumentException.class,()->BlockStateSpec.parse("minecraft:x[a=1"));
    }
}
