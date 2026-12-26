package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.*;

/**
 * Instructions spoken by the creator in "How to use Superfarm 8.0! PART 2" (bhkTvVuCTJo.webm,
 * docs/verification/transcripts/bhkTvVuCTJo.txt) for Sunflower, Moonflower, Wild Rose and Sugarcane.
 * Pure instruction/route model only; no live key-bind injection or player movement is claimed.
 */
public final class SuperfarmSpecialFarmInstructions {
    public static final int SPEED_ATTRIBUTE=350;
    public static final double START_YAW_DEGREES=135.0;
    public static final double WALKING_DIAGONAL_DEGREES=45.0;
    public static final double PITCH_NEAR_DEGREES=0.0;
    public static final List<String> CROPS=List.of("sunflower","moonflower","wild_rose","sugarcane");
    public enum Key { COMBINED_FORWARD_STRAFE_RIGHT_SPRINT, S_BACKWARD, A_STRAFE_LEFT, ATTACK_DESTROY }
    public record Step(String instruction,Key heldKey,boolean breakHeld,boolean pestMode) { }
    public static List<Step> loopSteps(){
        return List.of(
            new Step("Start in middle of Soul Sand block, not on its edge; face yaw135 with pitch near0; start at trapdoors so edges do not disrupt route",Key.COMBINED_FORWARD_STRAFE_RIGHT_SPRINT,true,false),
            new Step("At end swap combined key to S and walk backwards while breaking; pass carpets",Key.S_BACKWARD,true,false),
            new Step("At far end swap to A; most farms loop alternating between combined key and A",Key.A_STRAFE_LEFT,true,false),
            new Step("Pests: hold A while walking straight cancels Strafe Right so you can collect pests; after killing use saved spawn and warp garden",Key.A_STRAFE_LEFT,true,true));
    }
    public static Map<String,Object> setup(){ Map<String,Object> m=new LinkedHashMap<>(); m.put("speed",SPEED_ATTRIBUTE);m.put("yaw",START_YAW_DEGREES);m.put("pitch","close to zero");m.put("start","middle of block / at trapdoors");m.put("walkForward",Key.COMBINED_FORWARD_STRAFE_RIGHT_SPRINT);m.put("strafeRight",Key.COMBINED_FORWARD_STRAFE_RIGHT_SPRINT);m.put("sprint",Key.COMBINED_FORWARD_STRAFE_RIGHT_SPRINT);m.put("attackDestroy",Key.ATTACK_DESTROY);m.put("crops",CROPS);return m; }
    private SuperfarmSpecialFarmInstructions(){ }
}
