package io.github.bogdanvelicu.kelpie.agent.build;

/**
 * High-level harvest instructions extracted from the creator's "How to use Superfarm 8.0! PART 1" video
 * (82eA5N99Yro.webm, transcript docs/verification/transcripts/82eA5N99Yro.txt).
 * This is a state-machine description for our test harness, not a completed live movement/player-tool implementation.
 */
public final class GroveHarvestRouteInstructions {
    public static final int SPEED_ATTRIBUTE = 387;
    public static final int DEPTH_STRIDER_LEVEL = 2;
    public static final double EXPECTED_BLOCKS_PER_SECOND_AROUND = 20.0;
    /** Part1 usage video active-farming HUD frames (fps=1/10 montage): BPS20.0 with Yaw0.00/Pitch6.00. */
    public static final double OBSERVED_ACTIVE_HUD_YAW_DEGREES = 0.0;
    public static final double OBSERVED_ACTIVE_HUD_PITCH_DEGREES = 6.0;
    public static final double OBSERVED_ACTIVE_HUD_BPS = 20.0;
    public enum Direction { RIGHT, LEFT }
    public enum Phase { READY, FARMING, NEEDS_SET_SPAWN_BEFORE_LEAVE, WAITING_FOR_GARDEN_WARP, RESUMED, FINISHED }
    public record State(Phase phase, Direction direction, int speed, int depthStrider, boolean holdW, boolean holdBreak, boolean lockAngle, int cropProgressRemaining, boolean spawnSavedAtPose) { }
    private GroveHarvestRouteInstructions(){ }
    public static State ready(Direction direction,int remainingCrops){
        if(remainingCrops<0)throw new IllegalArgumentException("negative progress");
        return new State(remainingCrops==0?Phase.FINISHED:Phase.READY,direction,SPEED_ATTRIBUTE,DEPTH_STRIDER_LEVEL,false,false,true,remainingCrops,false);
    }
    /** Begin sweep: hold W + break, fixed angle; direction chosen once at start. */
    public static State beginFarming(State s){
        if(s.phase()!=Phase.READY) return s;
        return new State(Phase.FARMING,s.direction(),s.speed(),s.depthStrider(),true,true,true,s.cropProgressRemaining(),false);
    }
    /** Advance by harvested mature crop cells; progress is monotonic and never wraps. */
    public static State advance(State s,int cells){
        if(s.phase()!=Phase.FARMING||cells<0)return s;
        if(cells>=s.cropProgressRemaining())return new State(Phase.FINISHED,s.direction(),s.speed(),s.depthStrider(),false,false,true,0,s.spawnSavedAtPose());
        return new State(Phase.FARMING,s.direction(),s.speed(),s.depthStrider(),true,true,true,s.cropProgressRemaining()-cells,s.spawnSavedAtPose());
    }
    /** Pests full mid-run. Before leaving, stop at current pose and run creator instruction /set spawn with correct angle. */
    public static State markStopForPests(State s){
        if(s.phase()!=Phase.FARMING)return s;
        return new State(Phase.NEEDS_SET_SPAWN_BEFORE_LEAVE,s.direction(),s.speed(),s.depthStrider(),false,false,true,s.cropProgressRemaining(),false);
    }
    public static State saveSpawnAtStoppedPose(State s){
        if(s.phase()!=Phase.NEEDS_SET_SPAWN_BEFORE_LEAVE)return s;
        return new State(Phase.WAITING_FOR_GARDEN_WARP,s.direction(),s.speed(),s.depthStrider(),false,false,true,s.cropProgressRemaining(),true);
    }
    /** After setspawn, Etherwarp to roof/top to kill pests. */
    public static State etherwarpToRoofForPests(State s){
        if(s.phase()!=Phase.WAITING_FOR_GARDEN_WARP||!s.spawnSavedAtPose())return s;
        return new State(Phase.WAITING_FOR_GARDEN_WARP,s.direction(),s.speed(),s.depthStrider(),false,false,true,s.cropProgressRemaining(),true);
    }
    /** /warp garden returns to saved spawn; orientation must already be correct, then resume holding W + break without changing angle. */
    public static State warpGardenAndResume(State s){
        if(s.phase()!=Phase.WAITING_FOR_GARDEN_WARP||!s.spawnSavedAtPose())return s;
        return new State(Phase.RESUMED,s.direction(),s.speed(),s.depthStrider(),true,true,true,s.cropProgressRemaining(),true);
    }
    public static State continueAfterResume(State s){return s.phase()!=Phase.RESUMED?s:new State(Phase.FARMING,s.direction(),s.speed(),s.depthStrider(),true,true,true,s.cropProgressRemaining(),s.spawnSavedAtPose());}
    public static boolean satisfiesCreatorLoadout(State s){return s.speed()==SPEED_ATTRIBUTE&&s.depthStrider()==DEPTH_STRIDER_LEVEL;}
    public static boolean preservesFixedAngle(State s){return s.lockAngle();}
    public static boolean sameCropSweepRulesForPotatoCarrotNetherWart(){return true;} // creator: "potato, netherwart, and carrot are all the exact same"
}
