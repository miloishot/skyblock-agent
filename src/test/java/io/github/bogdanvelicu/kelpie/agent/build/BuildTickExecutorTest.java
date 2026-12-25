package io.github.bogdanvelicu.kelpie.agent.build;

import io.github.bogdanvelicu.kelpie.agent.movement.BridgeGeometry;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BuildTickExecutorTest {
    private record T(int x,int y,int z){}
    private static final BuildPlanner.Plan PLAN = BuildPlanner.plan(List.of(
            new BuildPlanner.Target(1,100,1,"minecraft:stone",0), new BuildPlanner.Target(2,100,1,"minecraft:stone",0)), 10);
    private static BridgeGeometry.Placement place(){ return BridgeGeometry.next(1,101,1,1,0,1.62); }
    private static final class Fake implements BuildTickExecutor.Access {
        final List<String> calls = new ArrayList<>(); boolean present=true, standing=true, align=true, prepare=true;
        public boolean alignForTarget(int o, BuildPlanner.Target t){ calls.add("align"+o); return align; }
        public boolean prepareBlock(int o, BuildPlanner.Target t){ calls.add("prepare"+o); return prepare; }
        public BridgeGeometry.Placement placementFor(int o, BuildPlanner.Target t){ calls.add("geometry"+o); return place(); }
        public void aimAt(int o, BridgeGeometry.Placement p){ calls.add("aim"+o); }
        public void requestPlace(int o){ calls.add("place"+o); }
        public boolean blockPresent(int o, BuildPlanner.Target t, BridgeGeometry.Placement p){ calls.add("observeBlock"+o); return present; }
        public void requestStep(int o, BridgeGeometry.Placement p){ calls.add("step"+o); }
        public boolean standingOn(int o, BridgeGeometry.Placement p){ calls.add("observeStand"+o); return standing; }
        public void releaseAll(String reason){ calls.add("release:"+reason); }
    }
    @Test
    void ordersThroughBlueprintTargetsAndRequiresObservedBlockBeforeStepThenDoneTerminal() {
        Fake f = new Fake(); BuildTickExecutor e = new BuildTickExecutor(PLAN, f, 5);
        assertEquals("place_requested", e.tick().reason());
        assertEquals("block_verified_step_requested", e.tick().reason());
        assertEquals("next_target_ready", e.tick().reason());
        e.tick(); e.tick();
        BuildTickExecutor.Progress done = e.tick();
        assertEquals(BuildTickExecutor.Status.DONE, done.status()); assertEquals(2, done.placedBlocks());
        assertEquals(List.of("align0","prepare0","geometry0","aim0","place0","observeBlock0","step0","observeStand0","align1","prepare1","geometry1","aim1","place1","observeBlock1","step1","observeStand1"), f.calls);
        int n=f.calls.size(); e.tick(); assertEquals(n,f.calls.size());
    }
    @Test
    void placementNotVerifiedNeverRequestsStepAndReleasesTerminal() {
        Fake f = new Fake(); f.present=false; BuildTickExecutor e = new BuildTickExecutor(PLAN, f, 2);
        e.tick(); e.tick();
        BuildTickExecutor.Progress p=e.tick();
        assertEquals(BuildTickExecutor.Status.STOPPED,p.status()); assertTrue(p.reason().contains("placement_not_verified_step_0"));
        assertFalse(f.calls.contains("step0")); assertTrue(f.calls.get(f.calls.size()-1).startsWith("release:"));
        int n=f.calls.size(); e.tick(); assertEquals(n,f.calls.size());
    }
    @Test
    void missingSourceStandingTimeoutAndRejectedPlanFailClosed() {
        Fake f = new Fake(); f.standing=false; BuildTickExecutor e = new BuildTickExecutor(PLAN,f,2);
        e.tick(); e.tick(); e.tick(); e.tick();
        BuildTickExecutor.Progress p=e.tick(); assertEquals(BuildTickExecutor.Status.STOPPED,p.status());
        assertTrue(p.reason().contains("standing_not_verified_step_0"));
        Fake no = new Fake(); no.prepare=false; BuildTickExecutor n=new BuildTickExecutor(PLAN,no,2);
        assertTrue(n.tick().reason().contains("missing_block_or_source"));
        BuildTickExecutor r=new BuildTickExecutor(new BuildPlanner.Plan(false,List.of(),Map.of(),"duplicate"),new Fake(),2);
        assertEquals(BuildTickExecutor.Status.STOPPED,r.tick().status());
    }

    @Test
    void generalPlacementCanAdvanceWithoutSteppingOntoNewBlock() {
        List<String> calls = new ArrayList<>();
        BuildTickExecutor.Access stay = new BuildTickExecutor.Access() {
            public boolean prepareBlock(int o, BuildPlanner.Target t) { calls.add("prepare"+o); return true; }
            public BridgeGeometry.Placement placementFor(int o, BuildPlanner.Target t) { calls.add("geometry"+o); return place(); }
            public void aimAt(int o, BridgeGeometry.Placement p) { calls.add("aim"+o); }
            public void requestPlace(int o) { calls.add("place"+o); }
            public boolean blockPresent(int o, BuildPlanner.Target t, BridgeGeometry.Placement p) { calls.add("observeBlock"+o); return true; }
            public void requestStep(int o, BridgeGeometry.Placement p) { calls.add("BAD_STEP"+o); }
            public boolean standingOn(int o, BridgeGeometry.Placement p) { calls.add("BAD_STANDING"+o); return false; }
            public boolean advanceWithoutStepping(int o, BuildPlanner.Target t, BridgeGeometry.Placement p) { calls.add("stay"+o); return true; }
            public void releaseAll(String reason) { calls.add("release:"+reason); }
        };
        BuildTickExecutor e = new BuildTickExecutor(PLAN, stay, 5);
        e.tick();
        assertEquals("next_target_ready", e.tick().reason());
        e.tick();
        BuildTickExecutor.Progress done = e.tick();
        assertEquals(BuildTickExecutor.Status.DONE, done.status());
        assertEquals(2, done.placedBlocks());
        assertTrue(calls.contains("stay0") && calls.contains("stay1"));
        assertFalse(calls.stream().anyMatch(c -> c.startsWith("BAD_") || c.startsWith("release:")));
        int n = calls.size(); e.tick(); assertEquals(n, calls.size());
    }
}
