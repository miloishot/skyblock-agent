package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class GroveBuildPlanTest {
    @Test void realBlueprintExpandsToTenOrderedBuildStagesWithFullStateCells(){
        Path f=Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/blueprints/grove-wheat-farm.schem");
        Assumptions.assumeTrue(Files.isRegularFile(f),"real blueprint absent");
        var r=SchematicLoader.load(f); assertTrue(r.ok(),r.reason());
        var plan=GroveBuildPlan.fromSchematic(r.schematic(),0,0,0);
        assertEquals(10,plan.size()); assertEquals(80236,GroveBuildPlan.totalCells(plan));
        assertEquals(8742,plan.get(0).cells().size()); assertEquals(8742,plan.get(1).cells().size()); assertEquals(8742,plan.get(2).cells().size());
        assertEquals(8742,plan.get(3).cells().size()); assertEquals(8127,plan.get(4).cells().size()); assertEquals(6774,plan.get(5).cells().size());
        assertEquals(8207,plan.get(6).cells().size()); assertEquals(8089,plan.get(7).cells().size()); assertEquals(5329,plan.get(8).cells().size()); assertEquals(8742,plan.get(9).cells().size());
        for(int i=0;i<10;i++){final int yy=i;assertEquals(i,plan.get(i).stage());assertEquals(i,plan.get(i).blueprintY());assertTrue(plan.get(i).cells().stream().allMatch(c->c.y()==yy));}
        assertTrue(plan.get(9).cells().stream().allMatch(c->c.state().id().equals("minecraft:glass")));
        var s5=plan.get(6); // interlayer y6 contains ladders/buttons/dirt/soul sand/farmland
        assertTrue(s5.cells().stream().anyMatch(c->c.state().id().equals("minecraft:ladder")&&c.state().properties().get("facing").equals("north")));
        assertTrue(plan.get(5).cells().stream().anyMatch(c->c.state().id().equals("minecraft:oak_button")&&c.state().properties().get("face").equals("ceiling")));
        // Each stage sorted Z then X.
        for(var st:plan){GroveBuildPlan.Cell prev=null;for(var c:st.cells()){if(prev!=null)assertTrue(c.z()>prev.z()||(c.z()==prev.z()&&c.x()>prev.x()));prev=c;}}
    }
}
