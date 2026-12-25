package io.github.bogdanvelicu.kelpie.agent.planner;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaskCompilerTest {
    @Test
    void forageGoalCompilesToExistingGenericTreeTemplateWithParameters() {
        TaskCompiler.CompileResult r = TaskCompiler.compile("Forage trees for wood and coins", "OAK", "The Park",
                1200, 64, "held_axe_only", false);
        assertTrue(r.compiled());
        assertEquals("verified_template:gather_tree_resource", r.reason());
        assertEquals("tree", r.activity().resource());
        assertEquals("logs", r.activity().yieldMetric());
        assertEquals(64, r.activity().targetYield());
        assertEquals(1200, r.activity().timeBudgetTicks());
        assertEquals("The Park", r.activity().areaScope());
        assertEquals("OAK", r.treeActivity().species());
        assertFalse(r.treeActivity().allowRegionalSweep());
        assertFalse(r.activity().toolPolicy().contains("throw"));
    }

    @Test
    void unknownGoalOrUnverifiedResourceIsRejectedAndNoProgramIsGenerated() {
        TaskCompiler.CompileResult ore = TaskCompiler.compile("mine diamonds", "DIAMOND", "Dwarven Mines", 1200, 10,
                "held_pickaxe", false);
        assertFalse(ore.compiled());
        assertTrue(ore.reason().contains("template_not_verified"));
        TaskCompiler.CompileResult unknown = TaskCompiler.compile("do taxes", null, "Hub", 1200, 1, "any", false);
        assertFalse(unknown.compiled());
        assertEquals("unknown_goal_or_template", unknown.reason());
        assertFalse(TaskCompiler.compile("forage trees for wood", "OAK", "Park", 0, 10, "held_axe_only", false).compiled());
        assertFalse(TaskCompiler.compile(null, null, null, 10, 10, null, false).compiled());
    }

    @Test
    void treeTemplateDefaultsAreExplicitParametersNotHardcodedSpeciesOrArea() {
        TaskCompiler.CompileResult oak = TaskCompiler.compile("chop logs", "OAK", "Park", 100, 10, null, false);
        TaskCompiler.CompileResult birch = TaskCompiler.compile("gather wood", "BIRCH", "Galatea", 100, 10, null, true);
        assertEquals("OAK", oak.treeActivity().species());
        assertEquals("Park", oak.activity().areaScope());
        assertEquals("held_axe_only", oak.activity().toolPolicy());
        assertEquals("BIRCH", birch.treeActivity().species());
        assertEquals("Galatea", birch.activity().areaScope());
        assertTrue(birch.treeActivity().allowRegionalSweep());
    }
}
