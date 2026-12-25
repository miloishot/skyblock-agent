package io.github.bogdanvelicu.kelpie.agent.movement;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BridgeTickExecutorTest {
    private static final BridgePlanner.Plan PLAN = new BridgePlanner.Plan(BridgePlanner.Status.BRIDGE, 2, 2, "straight_private_bridge_plan");
    private static final BridgeGeometry.Placement PLACE = BridgeGeometry.next(7,100,7,0,1,1.62);

    private static final class Fake implements BridgeTickExecutor.Access {
        final List<String> calls = new ArrayList<>();
        int blockDelay = 1, standDelay = 1, afterBlock = 0, afterStand = 0;
        boolean placeNever, standNever, noBlockAt = false;
        public boolean prepareBlock(int i) { calls.add("prepare"+i); return !noBlockAt; }
        public BridgeGeometry.Placement placementFor(int i) { calls.add("placement"+i); return PLACE; }
        public void aimAt(int i, BridgeGeometry.Placement p) { calls.add("aim"+i); }
        public void requestPlace(int i) { calls.add("place"+i); afterBlock = 0; }
        public boolean blockPresent(int i, BridgeGeometry.Placement p) { calls.add("observeBlock"+i); return !placeNever && ++afterBlock >= blockDelay; }
        public void requestStep(int i, BridgeGeometry.Placement p) { calls.add("step"+i); afterStand = 0; }
        public boolean standingOn(int i, BridgeGeometry.Placement p) { calls.add("observeStand"+i); return !standNever && ++afterStand >= standDelay; }
        public void releaseAll(String reason) { calls.add("release:"+reason); }
    }

    @Test
    void placeIsRequestedThenObservedThenStepOnlyAfterBlockVerifiedAndDoneIsTerminal() {
        Fake f = new Fake();
        BridgeTickExecutor e = new BridgeTickExecutor(PLAN, f, 5);
        assertEquals("place_requested", e.tick().reason());
        assertEquals("block_verified_step_requested", e.tick().reason());
        assertEquals("next_block_ready", e.tick().reason());
        assertEquals("place_requested", e.tick().reason());
        assertEquals("block_verified_step_requested", e.tick().reason());
        BridgeTickExecutor.Progress done = e.tick();
        assertEquals(BridgeTickExecutor.Status.DONE, done.status());
        assertEquals(2, done.placedBlocks());
        assertEquals(List.of("prepare0","placement0","aim0","place0","observeBlock0","step0","observeStand0","prepare1","placement1","aim1","place1","observeBlock1","step1","observeStand1"), f.calls);
        int n = f.calls.size(); assertEquals(BridgeTickExecutor.Status.DONE, e.tick().status()); assertEquals(n, f.calls.size());
    }

    @Test
    void blockNeverPresentNeverRequestsStepAndTimesOutClosed() {
        Fake f = new Fake(); f.placeNever = true;
        BridgeTickExecutor e = new BridgeTickExecutor(PLAN, f, 3);
        e.tick(); e.tick(); e.tick();
        BridgeTickExecutor.Progress p = e.tick();
        assertEquals(BridgeTickExecutor.Status.STOPPED, p.status());
        assertTrue(p.reason().contains("placement_not_verified_step_0"));
        assertFalse(f.calls.contains("step0"), "no step request before real block presence");
        assertTrue(f.calls.get(f.calls.size()-1).startsWith("release:"));
        int n=f.calls.size(); e.tick(); assertEquals(n,f.calls.size());
    }

    @Test
    void standingTimeoutMissingBlockAndAccessExceptionFailClosed() {
        Fake f = new Fake(); f.standNever = true;
        BridgeTickExecutor e = new BridgeTickExecutor(PLAN, f, 2);
        e.tick(); e.tick(); e.tick(); e.tick();
        BridgeTickExecutor.Progress p = e.tick();
        assertEquals(BridgeTickExecutor.Status.STOPPED, p.status());
        assertTrue(p.reason().contains("standing_not_verified_step_0"));
        assertFalse(f.calls.contains("prepare1"));
        Fake missing = new Fake(); missing.noBlockAt = true;
        BridgeTickExecutor m = new BridgeTickExecutor(PLAN, missing, 2);
        assertEquals("no_placeable_block_for_step_0", m.tick().reason());
        assertTrue(missing.calls.get(0).equals("prepare0") && missing.calls.get(1).startsWith("release:"));
        BridgeTickExecutor rejected = new BridgeTickExecutor(new BridgePlanner.Plan(BridgePlanner.Status.STOP,0,0,"hazard"), new Fake(), 2);
        assertEquals(BridgeTickExecutor.Status.STOPPED, rejected.tick().status());
    }

    @Test
    void alignmentWaitIsBoundedTimesOutAndReleasesWithoutPreparingOrPlacing() {
        List<String> calls = new ArrayList<>();
        BridgeTickExecutor.Access waiting = new BridgeTickExecutor.Access() {
            public boolean alignForPlacement(int ordinal) { calls.add("align"+ordinal); return false; }
            public boolean prepareBlock(int ordinal) { calls.add("prepare"+ordinal); return true; }
            public BridgeGeometry.Placement placementFor(int ordinal) { calls.add("placement"+ordinal); return PLACE; }
            public void aimAt(int ordinal, BridgeGeometry.Placement p) { calls.add("aim"+ordinal); }
            public void requestPlace(int ordinal) { calls.add("place"+ordinal); }
            public boolean blockPresent(int ordinal, BridgeGeometry.Placement p) { calls.add("observeBlock"+ordinal); return true; }
            public void requestStep(int ordinal, BridgeGeometry.Placement p) { calls.add("step"+ordinal); }
            public boolean standingOn(int ordinal, BridgeGeometry.Placement p) { calls.add("observeStand"+ordinal); return true; }
            public void releaseAll(String reason) { calls.add("release:"+reason); }
        };
        BridgeTickExecutor e = new BridgeTickExecutor(PLAN, waiting, 3);
        assertEquals("waiting_for_safe_edge_alignment", e.tick().reason());
        assertEquals("waiting_for_safe_edge_alignment", e.tick().reason());
        BridgeTickExecutor.Progress stop = e.tick();
        assertEquals(BridgeTickExecutor.Status.STOPPED, stop.status());
        assertEquals("alignment_timeout_step_0", stop.reason());
        assertEquals(0, stop.placedBlocks());
        assertFalse(calls.stream().anyMatch(c -> c.startsWith("prepare") || c.startsWith("place") || c.startsWith("aim")));
        assertEquals("release:alignment_timeout_step_0", calls.get(calls.size()-1));
        int n = calls.size(); e.tick(); assertEquals(n, calls.size());
    }
}
