package io.github.bogdanvelicu.kelpie.agent.movement;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BridgeExecutorTest {
    private static final BridgePlanner.Plan PLAN = new BridgePlanner.Plan(BridgePlanner.Status.BRIDGE, 3, 3, "straight_private_bridge_plan");

    private static final class Fake implements BridgeExecutor.Access {
        final List<String> calls = new ArrayList<>();
        int prepare = 99, place = 99, step = 99;
        int prepareLimit = 99;
        boolean placeThrows;
        public boolean prepareBlock(int i) { calls.add("prepare" + i); return i < prepareLimit; }
        public BridgeExecutor.PlaceResult placeAndObserve(int i) {
            calls.add("place" + i);
            if (placeThrows) throw new IllegalStateException("boom");
            return i < place ? BridgeExecutor.PlaceResult.APPEARED : i == place ? BridgeExecutor.PlaceResult.NOT_APPEARED : BridgeExecutor.PlaceResult.HAZARD_OR_SAFETY_STOP;
        }
        public BridgeExecutor.StepResult stepAndObserve(int i) { calls.add("step" + i); return i < step ? BridgeExecutor.StepResult.STANDING_ON_NEW_BLOCK : i == step ? BridgeExecutor.StepResult.NOT_STANDING : BridgeExecutor.StepResult.HAZARD_OR_SAFETY_STOP; }
        public void releaseAll(String reason) { calls.add("release:" + reason); }
    }

    @Test
    void placesVerifiesThenStepsEachBlockInOrderUntilDoneWithoutRepeating() {
        Fake f = new Fake();
        BridgeExecutor e = new BridgeExecutor(PLAN, f);
        for (int i = 0; i < 2; i++) {
            BridgeExecutor.Progress p = e.tick();
            assertEquals(BridgeExecutor.Status.RUNNING, p.status());
            assertEquals(i + 1, p.placedBlocks());
        }
        BridgeExecutor.Progress done = e.tick();
        assertEquals(BridgeExecutor.Status.DONE, done.status());
        assertEquals(3, done.placedBlocks());
        assertEquals("bridge_completed_and_verified", done.reason());
        assertEquals(List.of("prepare0","place0","step0","prepare1","place1","step1","prepare2","place2","step2"), f.calls);
        int size = f.calls.size();
        assertEquals(BridgeExecutor.Status.DONE, e.tick().status());
        assertEquals(size, f.calls.size(), "terminal task must not actuate again");
    }

    @Test
    void failedPlacementNeverStepsAndReleasesImmediately() {
        Fake f = new Fake(); f.place = 1; f.step = 99;
        BridgeExecutor e = new BridgeExecutor(PLAN, f);
        assertEquals(BridgeExecutor.Status.RUNNING, e.tick().status());
        BridgeExecutor.Progress stopped = e.tick();
        assertEquals(BridgeExecutor.Status.STOPPED, stopped.status());
        assertEquals(1, stopped.placedBlocks());
        assertTrue(stopped.reason().contains("placement_not_verified_step_1"));
        assertEquals(List.of("prepare0","place0","step0","prepare1","place1","release:placement_not_verified_step_1"), f.calls);
        int size = f.calls.size();
        assertEquals(BridgeExecutor.Status.STOPPED, e.tick().status());
        assertEquals(size, f.calls.size());
    }

    @Test
    void failedStepOrHazardStopsWithNoFurtherActuation() {
        Fake stepFail = new Fake(); stepFail.step = 0;
        BridgeExecutor e = new BridgeExecutor(PLAN, stepFail);
        BridgeExecutor.Progress p = e.tick();
        assertEquals(BridgeExecutor.Status.STOPPED, p.status());
        assertTrue(p.reason().contains("step_not_standing_on_new_block_0"));
        assertEquals(List.of("prepare0","place0","step0","release:step_not_standing_on_new_block_0"), stepFail.calls);
        Fake hazard = new Fake(); hazard.place = -1;
        Fake h = new Fake(); h.place = -1;
        BridgeExecutor he = new BridgeExecutor(PLAN, h);
        BridgeExecutor.Progress hp = he.tick();
        assertEquals(BridgeExecutor.Status.STOPPED, hp.status());
        assertTrue(hp.reason().contains("hazard_or_safety_stop"));
        assertEquals(0, hp.placedBlocks());
        assertTrue(h.calls.get(h.calls.size()-1).startsWith("release:"));
        assertEquals(3, h.calls.size());
    }

    @Test
    void missingBlockOrRejectedPlanNeverPlacesAndThrowsFromAccessAreFailClosedOnlyOnRelease() {
        Fake noBlock = new Fake(); noBlock.prepareLimit = 1;
        BridgeExecutor e = new BridgeExecutor(PLAN, noBlock);
        e.tick(); BridgeExecutor.Progress p = e.tick();
        assertEquals(BridgeExecutor.Status.STOPPED, p.status());
        assertEquals("no_placeable_block_for_step_1", p.reason());
        assertEquals(List.of("prepare0","place0","step0","prepare1","release:no_placeable_block_for_step_1"), noBlock.calls);
        Fake untouched = new Fake();
        BridgeExecutor noPlan = new BridgeExecutor(new BridgePlanner.Plan(BridgePlanner.Status.NO_BRIDGE,0,0,"walkable_ground_no_bridge_needed"), untouched);
        BridgeExecutor.Progress np = noPlan.tick();
        assertEquals(BridgeExecutor.Status.STOPPED, np.status());
        assertTrue(np.reason().startsWith("plan_not_bridge:"));
        assertTrue(untouched.calls.isEmpty(), "rejected plan never actuates");
    }
}
