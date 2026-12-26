package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.bogdanvelicu.kelpie.agent.build.GroveHarvestRouteInstructions.*;

class GroveHarvestRouteInstructionsTest {
    @Test void creatorSpeedDepthStriderHoldWBrakeAndPestCheckpointPreserveProgressAndAngle(){
        var s=ready(Direction.RIGHT,10834); assertTrue(satisfiesCreatorLoadout(s)); assertFalse(s.holdW()); assertTrue(preservesFixedAngle(s));
        s=beginFarming(s); assertEquals(Phase.FARMING,s.phase()); assertTrue(s.holdW()); assertTrue(s.holdBreak()); assertEquals(Direction.RIGHT,s.direction()); assertEquals(387,s.speed()); assertEquals(2,s.depthStrider());
        s=advance(s,4000); assertEquals(6834,s.cropProgressRemaining()); assertEquals(Phase.FARMING,s.phase());
        s=markStopForPests(s); assertEquals(Phase.NEEDS_SET_SPAWN_BEFORE_LEAVE,s.phase()); assertFalse(s.holdW()); assertFalse(s.holdBreak()); assertEquals(6834,s.cropProgressRemaining()); assertTrue(preservesFixedAngle(s));
        var premature=warpGardenAndResume(s); assertEquals(Phase.NEEDS_SET_SPAWN_BEFORE_LEAVE,premature.phase(),"cannot resume before saving spawn");
        s=saveSpawnAtStoppedPose(s); assertTrue(s.spawnSavedAtPose()); assertEquals(6834,s.cropProgressRemaining());
        s=etherwarpToRoofForPests(s); assertEquals(Phase.WAITING_FOR_GARDEN_WARP,s.phase()); assertEquals(6834,s.cropProgressRemaining());
        s=warpGardenAndResume(s); assertEquals(Phase.RESUMED,s.phase()); assertTrue(s.holdW()); assertTrue(s.holdBreak()); assertTrue(preservesFixedAngle(s)); assertEquals(Direction.RIGHT,s.direction()); assertEquals(6834,s.cropProgressRemaining());
        s=continueAfterResume(s); assertEquals(Phase.FARMING,s.phase()); s=advance(s,6834); assertEquals(Phase.FINISHED,s.phase()); assertEquals(0,s.cropProgressRemaining()); assertFalse(s.holdW()); assertFalse(s.holdBreak());
        assertTrue(sameCropSweepRulesForPotatoCarrotNetherWart()); assertEquals(Direction.LEFT,ready(Direction.LEFT,10).direction());
        assertTrue(EXPECTED_BLOCKS_PER_SECOND_AROUND>=19.5&&EXPECTED_BLOCKS_PER_SECOND_AROUND<=20.5);
        assertEquals(0.0,OBSERVED_ACTIVE_HUD_YAW_DEGREES); assertEquals(6.0,OBSERVED_ACTIVE_HUD_PITCH_DEGREES); assertEquals(20.0,OBSERVED_ACTIVE_HUD_BPS);
    }
}
