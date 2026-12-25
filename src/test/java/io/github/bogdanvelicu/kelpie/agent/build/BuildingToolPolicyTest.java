package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class BuildingToolPolicyTest {
    private static final BuildingToolPolicy.ObservedTool WAND = new BuildingToolPolicy.ObservedTool("§6Builder's Wand",
            List.of("§6Ability: Grand Architect §e§lRIGHT CLICK", "§7Right-Click the face of a block to", "§7extend all connected block faces."));
    private static final BuildingToolPolicy.ObservedTool RULER = new BuildingToolPolicy.ObservedTool("§6Builder's Ruler",
            List.of("§6Ability: Area Planner §e§lRIGHT CLICK", "§7Right-Click the top of a block", "§7to place a line of blocks."));
    @Test
    void exactObservedWandAndRulerAbilitiesIdentifyOnlyRightClickBuildModes() {
        assertEquals(BuildingToolPolicy.Kind.BUILDER_WAND,BuildingToolPolicy.identify(WAND));
        assertEquals(BuildingToolPolicy.Kind.BUILDER_RULER,BuildingToolPolicy.identify(RULER));
        assertEquals(BuildingToolPolicy.Mode.WAND_EXTEND_FACE,BuildingToolPolicy.modeFor(WAND,true,false,false,false));
        assertEquals(BuildingToolPolicy.Mode.RULER_PLACE_LINE,BuildingToolPolicy.modeFor(RULER,true,false,false,false));
        assertEquals(BuildingToolPolicy.Mode.NONE,BuildingToolPolicy.modeFor(WAND,false,false,false,false));
        assertEquals(BuildingToolPolicy.Mode.NONE,BuildingToolPolicy.modeFor(RULER,true,false,true,false));
    }
    @Test
    void unknownOrWrongLoreToolsAndCollectionStorageModesFailClosedByDefault() {
        BuildingToolPolicy.ObservedTool fake = new BuildingToolPolicy.ObservedTool("Builder's Wand", List.of("Right-Click to extend all connected block faces."));
        assertEquals(BuildingToolPolicy.Kind.NONE,BuildingToolPolicy.identify(fake));
        assertEquals(BuildingToolPolicy.Kind.NONE,BuildingToolPolicy.identify(new BuildingToolPolicy.ObservedTool("Builder's Ruler",List.of("Right-click to place blocks"))));
        assertEquals(BuildingToolPolicy.Mode.NONE,BuildingToolPolicy.modeFor(RULER,false,true,false,false));
        assertEquals(BuildingToolPolicy.Mode.RULER_COLLECT_LINE,BuildingToolPolicy.modeFor(RULER,false,true,false,true));
        assertEquals(BuildingToolPolicy.Mode.OPEN_STORAGE,BuildingToolPolicy.modeFor(WAND,false,false,true,true));
        assertEquals(BuildingToolPolicy.Mode.NONE,BuildingToolPolicy.modeFor(WAND,false,true,false,true));
        assertEquals(BuildingToolPolicy.Kind.NONE,BuildingToolPolicy.identify(null));
    }
}
