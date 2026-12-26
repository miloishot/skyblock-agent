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
        var s = loaded.schematic(); assertEquals(7, s.width()); assertEquals(7, s.length()); assertEquals(2, s.height());
        Map<String,Integer> counts = new HashMap<>(); for (var b : s.blocks()) counts.merge(b.blockId(), 1, Integer::sum);
        assertEquals(20, counts.get("minecraft:farmland[moisture=7]"));
        assertEquals(15, counts.get("minecraft:water[level=0]"));
        assertEquals(20, counts.get("minecraft:wheat[age=0]"));
        assertEquals(6, counts.get("minecraft:stone"));
        var targets = SchematicLoader.toTargets(s, 0, 0, 0, Set.of("minecraft:farmland[moisture=7]", "minecraft:water[level=0]", "minecraft:wheat[age=0]", "minecraft:stone"));
        assertTrue(targets.ok(), targets.reason()); assertEquals(61, targets.targets().size());
        Files.deleteIfExists(file);
    }
    @Test void operationalPlanIsDerivedFromSchematicPaletteNotFixedCoordinates() throws Exception {
        Path file = Files.createTempFile("one-plot-wheat-plan", ".schem");
        try (InputStream in = OperationalFarmSchematicTest.class.getResourceAsStream("/schematics/one_plot_wheat_farm.schem")) { Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING); }
        var s = SchematicLoader.load(file).schematic();
        var plan = OperationalFarmPlan.fromSchematic(s, 5, -60, 5);
        assertEquals(20, plan.farmland().size()); assertEquals(15, plan.water().size()); assertEquals(20, plan.wheat().size());
        assertEquals(4, plan.seedDirt().size());
        assertEquals(java.util.Set.of(5, 7, 9, 11), plan.seedDirt().stream().map(OperationalFarmPlan.Cell::x).collect(java.util.stream.Collectors.toSet()));
        assertTrue(plan.seedDirt().stream().allMatch(c -> c.y() == -60 && c.z() == 10));
        assertEquals(6, plan.structuralStone().size());
        assertEquals(16, plan.northFaceExtrusions().size());
        assertEquals(4, plan.northFaceExtrusions().stream().filter(c -> c.x() == 5).count());
        assertEquals(3, OperationalFarmPlan.toolStages().size());
        Files.deleteIfExists(file);
    }
}
