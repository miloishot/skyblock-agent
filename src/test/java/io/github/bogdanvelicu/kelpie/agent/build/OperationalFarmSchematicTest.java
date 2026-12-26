package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import java.io.InputStream;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class OperationalFarmSchematicTest {
    @Test void trustedSinglePlotWheatSchematicLoadsAllOperationalLayers() throws Exception {
        Path file = Files.createTempFile("one-plot-wheat-farm", ".schem");
        try (InputStream in = OperationalFarmSchematicTest.class.getResourceAsStream("/schematics/one_plot_wheat_farm.schem")) {
            assertNotNull(in, "single plot schematic resource missing"); Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
        }
        var loaded = SchematicLoader.load(file); assertTrue(loaded.ok(), loaded.reason());
        var s = loaded.schematic(); assertEquals(7, s.width()); assertEquals(5, s.length()); assertEquals(2, s.height());
        Map<String,Integer> counts = new HashMap<>(); for (var b : s.blocks()) counts.merge(b.blockId(), 1, Integer::sum);
        assertEquals(20, counts.get("minecraft:farmland[moisture=7]"));
        assertEquals(15, counts.get("minecraft:water[level=0]"));
        assertEquals(20, counts.get("minecraft:wheat[age=0]"));
        var targets = SchematicLoader.toTargets(s, 0, 0, 0, Set.of("minecraft:farmland[moisture=7]", "minecraft:water[level=0]", "minecraft:wheat[age=0]"));
        assertTrue(targets.ok(), targets.reason()); assertEquals(55, targets.targets().size());
        Files.deleteIfExists(file);
    }
}
