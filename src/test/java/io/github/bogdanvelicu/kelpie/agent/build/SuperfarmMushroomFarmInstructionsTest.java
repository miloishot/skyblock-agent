package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SuperfarmMushroomFarmInstructionsTest {
    @Test void mushroomInstructionsEncodeExactSpokenNumbersAndKeys(){
        assertEquals(259,SuperfarmMushroomFarmInstructions.SPEED_CAP); assertEquals(26.57,SuperfarmMushroomFarmInstructions.BASE_YAW_DEGREES,1e-6); assertEquals(116.57,SuperfarmMushroomFarmInstructions.ROTATED_ADD_90_YAW_DEGREES,1e-6); assertEquals(0.0,SuperfarmMushroomFarmInstructions.PITCH_DEGREES); assertEquals(20.0,SuperfarmMushroomFarmInstructions.REPORTED_BLOCKS_PER_SECOND);
        var steps=SuperfarmMushroomFarmInstructions.keySteps(); assertEquals(4,steps.size()); assertEquals(SuperfarmMushroomFarmInstructions.HeldKey.S_BACKWARDS,steps.get(0).key()); assertEquals(SuperfarmMushroomFarmInstructions.HeldKey.S_BACKWARDS,steps.get(1).key()); assertEquals(SuperfarmMushroomFarmInstructions.HeldKey.W_FORWARDS,steps.get(3).key());
        assertEquals(List.of("Stop where you are while farming","Set your spawn there (creator says can use keybind or manual)","TP to plot (creator on plot1)","Etherwarp twice to land right in the middle"),SuperfarmMushroomFarmInstructions.pestProcedure());
    }
}
