package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SuperfarmSpecialFarmInstructionsTest {
    @Test void part2InstructionsEncodeSpeed350Yaw135AndCombinedKeyLoop(){
        var s=SuperfarmSpecialFarmInstructions.setup();
        assertEquals(350,s.get("speed")); assertEquals(135.0,s.get("yaw")); assertEquals("close to zero",s.get("pitch"));
        assertEquals(List.of("sunflower","moonflower","wild_rose","sugarcane"),s.get("crops"));
        assertEquals(SuperfarmSpecialFarmInstructions.Key.COMBINED_FORWARD_STRAFE_RIGHT_SPRINT,s.get("walkForward"));
        assertEquals(s.get("walkForward"),s.get("strafeRight")); assertEquals(s.get("walkForward"),s.get("sprint"));
        assertEquals(SuperfarmSpecialFarmInstructions.Key.ATTACK_DESTROY,s.get("attackDestroy")); assertNotEquals(s.get("walkForward"),s.get("attackDestroy"));
        var steps=SuperfarmSpecialFarmInstructions.loopSteps(); assertEquals(4,steps.size()); assertTrue(steps.stream().allMatch(x->x.breakHeld()));
        assertEquals(SuperfarmSpecialFarmInstructions.Key.S_BACKWARD,steps.get(1).heldKey()); assertEquals(SuperfarmSpecialFarmInstructions.Key.A_STRAFE_LEFT,steps.get(2).heldKey()); assertTrue(steps.get(3).pestMode());
        assertEquals(45.0,SuperfarmSpecialFarmInstructions.WALKING_DIAGONAL_DEGREES);
    }
}
