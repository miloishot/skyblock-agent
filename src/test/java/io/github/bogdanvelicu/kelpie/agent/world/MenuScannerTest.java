package io.github.bogdanvelicu.kelpie.agent.world;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenuScannerTest {
    @Test
    void probesRequirePausedActionsAndPrivateIslandOrGardenOnly() {
        MenuScanner m = new MenuScanner();
        assertEquals("actions_not_paused", m.begin("SKILLS", "private_island", false).reason());
        assertEquals("unsafe_world_scope", m.begin("SKILLS", "hub", true).reason());
        assertEquals("unsafe_world_scope", m.begin("SKILLS", "unknown", true).reason());
        assertTrue(m.begin("SKILLS", "private_island", true).allowed());
        assertTrue(m.begin("COLLECTIONS", "garden", true).allowed());
        assertEquals("unknown_menu", m.begin("hub_bank", "private_island", true).reason());
        assertEquals(MenuScanner.Status.UNKNOWN_STOP, m.begin("hub_bank", "garden", true).status());
        assertFalse(m.begin("QUESTS", "private_island", false).allowed());
    }

    @Test
    void matchingScreenIsReadOnlyAndMismatchMandatesClose() {
        MenuScanner m = new MenuScanner();
        MenuScanner.Probe probe = m.begin("skills", "garden", true).probe();
        assertEquals("Skills", probe.expectedTitle());
        MenuScanner.ReadResult ok = m.observe(new MenuScanner.ScreenReading("  sKiLlS ",
                List.of(new MenuScanner.SlotReading(0, "Farming", List.of("Level 1")))), true);
        assertTrue(ok.readable());
        assertEquals(1, ok.slots().size());
        assertEquals("SKILLS", ok.facts().get("menu"));
        assertFalse(ok.shouldClose());

        MenuScanner.ReadResult wrong = m.observe(new MenuScanner.ScreenReading("Bank", List.of()), true);
        assertEquals(MenuScanner.Status.UNKNOWN_STOP, wrong.status());
        assertEquals("unexpected_screen", wrong.reason());
        assertTrue(wrong.shouldClose());
        assertEquals("no_active_probe", m.observe(new MenuScanner.ScreenReading("Skills", List.of()), true).reason());
    }

    @Test
    void unreadableOrUnpausedScreenStopsAndBoundedTicksExpire() {
        MenuScanner m = new MenuScanner();
        m.begin("MINIONS", "private_island", true);
        MenuScanner.ReadResult unreadable = m.observe(new MenuScanner.ScreenReading("Minions", null), true);
        assertEquals("unreadable_slots", unreadable.reason());
        assertTrue(unreadable.shouldClose());

        m.begin("MINIONS", "private_island", true);
        assertEquals("actions_not_paused", m.observe(new MenuScanner.ScreenReading("Minions", List.of()), false).reason());
        m.begin("MINIONS", "private_island", true);
        MenuScanner.ReadResult last = null;
        for (int i = 0; i <= 40; i++) {
            last = m.observe(new MenuScanner.ScreenReading("Minions", List.of()), true);
        }
        assertEquals("probe_timeout", last.reason());
        assertTrue(last.shouldClose());
        assertEquals(MenuScanner.Status.CLOSED, m.close().status());
    }
}
