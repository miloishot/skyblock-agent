package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.*;

/** Exact creator instructions transcribed from "How to use Superfarm 8.0! PART 3 | Mushroom" (_kyyeeEf1ME). */
public final class SuperfarmMushroomFarmInstructions {
    public static final int SPEED_CAP=259;
    public static final double BASE_YAW_DEGREES=26.57;
    public static final double ROTATED_ADD_90_YAW_DEGREES=BASE_YAW_DEGREES+90.0; // creator:116.57 on their plot
    public static final double PITCH_DEGREES=0.0;
    public static final double REPORTED_BLOCKS_PER_SECOND=20.0;
    public enum HeldKey { S_BACKWARDS, W_FORWARDS }
    public record KeyStep(String stage,HeldKey key,String instruction) { }
    public static List<KeyStep> keySteps(){return List.of(
        new KeyStep("start",HeldKey.S_BACKWARDS,"Start on the bottom row to learn the staircase; face yaw depending on plot (creator add90:116.57) with pitch zero; set speed cap259; start breaking."),
        new KeyStep("trapdoors_behind",HeldKey.S_BACKWARDS,"With trapdoors behind you hold S; creator observes20 blocks/second."),
        new KeyStep("staircase",HeldKey.S_BACKWARDS,"At staircase the route rises then farms from the side; still observed20 blocks/second going down."),
        new KeyStep("upper_run",HeldKey.W_FORWARDS,"Once there, switch to W; basically alternate between W and S.")); }
    public static List<String> pestProcedure(){return List.of("Stop where you are while farming","Set your spawn there (creator says can use keybind or manual)","TP to plot (creator on plot1)","Etherwarp twice to land right in the middle");}
    private SuperfarmMushroomFarmInstructions(){ }
}
