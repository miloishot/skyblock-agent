package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BuildDebugModelTest {
    private static BuildPlanner.Target t(int x,int y,int z,int layer){return new BuildPlanner.Target(x,y,z,"minecraft:stone",layer);}
    @Test
    void snapshotMarksCompletedNextPendingAndNeverClaimsGhostsAreReal() {
        BuildPlanner.Plan p = BuildPlanner.plan(List.of(t(1,100,1,0),t(2,100,1,0),t(3,100,1,1)),10);
        BuildDebugModel.Snapshot s = BuildDebugModel.snapshot(p,1,0,true,"waiting_for_observed_block","block_not_present_yet");
        assertEquals(4,s.ghosts().size(),"three plan ghosts plus one explicit valid-target highlight");
        assertEquals(BuildDebugModel.GhostState.COMPLETED,s.ghosts().get(0).state());
        assertEquals(BuildDebugModel.GhostState.NEXT,s.ghosts().get(1).state());
        assertEquals(BuildDebugModel.GhostState.PENDING,s.ghosts().get(2).state());
        assertEquals(BuildDebugModel.GhostState.VALID_TARGET,s.ghosts().get(3).state());
        assertTrue(s.debugOnly());
        assertTrue(s.hudLines().stream().anyMatch(x->x.contains("waiting_for_observed_block")));
        assertTrue(s.hudLines().stream().anyMatch(x->x.contains("not real blocks")));
        assertEquals(0xFF00FF66,BuildDebugModel.color(BuildDebugModel.GhostState.NEXT));
        assertEquals(0xFFFF3333,BuildDebugModel.color(BuildDebugModel.GhostState.REJECTED));
    }
    @Test
    void completedPlanOnlyHasCompletedGhostsAndRejectedMissingPlanShowsReason() {
        BuildPlanner.Plan p = BuildPlanner.plan(List.of(t(1,100,1,0)),10);
        BuildDebugModel.Snapshot done = BuildDebugModel.snapshot(p,1,2,false,"done","bridge_completed_and_verified");
        assertEquals(1,done.ghosts().size());
        assertEquals(BuildDebugModel.GhostState.COMPLETED,done.ghosts().get(0).state());
        assertTrue(done.hudLines().stream().anyMatch(x->x.contains("rejected=2")));
        BuildDebugModel.Snapshot missing = BuildDebugModel.snapshot(null,0,0,true,"idle",null);
        assertTrue(missing.ghosts().isEmpty());
        assertTrue(missing.hudLines().get(0).contains("no accepted plan"));
    }
}
