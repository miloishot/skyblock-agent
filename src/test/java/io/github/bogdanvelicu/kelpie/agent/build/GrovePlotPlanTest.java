package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class GrovePlotPlanTest {
    @Test void summarizesRealExtractedGroveWheatBlueprintIntoConstructionStages(){
        Path f=Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/blueprints/grove-wheat-farm.schem");
        Assumptions.assumeTrue(Files.isRegularFile(f),"real extracted blueprint absent");
        var r=SchematicLoader.load(f); assertTrue(r.ok(),r.reason()); var p=GrovePlotPlan.summarize(r.schematic()); var c=p.categories();
        assertEquals(94,p.width()); assertEquals(10,p.height()); assertEquals(93,p.length()); assertEquals(80236,p.nonAir());
        assertEquals(26226,c.get("foundation_dirt")); assertEquals(12968,c.get("interlayer_dirt")); assertEquals(2789,c.get("interlayer_soul_sand"));
        assertEquals(11857,c.get("hydrated_farmland")); assertEquals(10834,c.get("wheat_crops")); assertEquals(8742,c.get("glass_roof"));
        assertEquals(3950,c.get("water")); assertEquals(1291,c.get("ladders")); assertEquals(1271,c.get("oak_buttons")); assertEquals(233,c.get("oak_fence_gates"));
        assertTrue(c.get("player_heads")>=75); assertEquals(9,p.stages().size());
        assertTrue(c.keySet().stream().noneMatch(k->k.startsWith("other:")),"unexpected blueprint block category");
    }
}
