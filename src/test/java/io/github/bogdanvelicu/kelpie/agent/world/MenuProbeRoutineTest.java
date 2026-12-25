package io.github.bogdanvelicu.kelpie.agent.world;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenuProbeRoutineTest {
    private static class FakeAccess implements MenuProbeRoutine.Access {
        boolean paused = true;
        String scope = "private_island";
        MenuScanner.ScreenReading screen;
        boolean closed;
        final List<MenuScanner.Menu> opened = new ArrayList<>();
        int closes;

        @Override public boolean actionsPaused() { return paused; }
        @Override public String worldScope() { return scope; }
        @Override public void requestOpen(MenuScanner.Menu menu) { opened.add(menu); screen = null; closed = false; }
        @Override public MenuScanner.ScreenReading readScreen() { return screen; }
        @Override public boolean isScreenClosed() { return closed; }
        @Override public void requestClose() { closes++; closed = true; }
    }

    private static MenuScanner.ScreenReading skills() {
        return new MenuScanner.ScreenReading("Skills", List.of(new MenuScanner.SlotReading(1, "Farming", List.of("Level 1"))));
    }

    @Test
    void allowedProbeOpensReadsRequestsCloseAndWaitsUntilClosed() {
        MenuProbeRoutine routine = new MenuProbeRoutine();
        FakeAccess a = new FakeAccess();
        assertEquals(MenuProbeRoutine.State.OPENING, routine.start("SKILLS", a).state());
        assertEquals(List.of(MenuScanner.Menu.SKILLS), a.opened);
        a.screen = skills();
        MenuProbeRoutine.Outcome afterRead = routine.tick(a);
        assertEquals(MenuProbeRoutine.State.CLOSING, afterRead.state());
        assertEquals(1, a.closes);
        assertEquals(1, afterRead.slots().size());
        assertEquals("SKILLS", afterRead.facts().get("menu"));
        // fake closes immediately; next tick observes closed and finishes with data preserved
        MenuProbeRoutine.Outcome done = routine.tick(a);
        assertTrue(done.done());
        assertEquals("read_complete_closed", done.reason());
        assertEquals(1, done.slots().size());
        assertTrue(routine.tick(a).done(), "terminal state staysdone");
        assertEquals(1, a.closes);
    }

    @Test
    void unknownMenuUnsafeWorldOrPausedDenialNeverOpensOrClicks() {
        FakeAccess a = new FakeAccess();
        MenuProbeRoutine r = new MenuProbeRoutine();
        assertEquals(MenuProbeRoutine.State.DENIED, r.start("SKILLS", new FakeAccess() {{ paused = false; }}).state());
        assertEquals(MenuProbeRoutine.State.DENIED, r.start("COLLECTIONS", new FakeAccess() {{ scope = "hub"; }}).state());
        assertEquals(MenuProbeRoutine.State.STOPPED, r.start("not_a_menu", a).state());
        assertTrue(a.opened.isEmpty());
        assertEquals(0, a.closes);
        MenuProbeRoutine.Outcome noAccess = r.start("SKILLS", null);
        assertEquals(MenuProbeRoutine.State.DENIED, noAccess.state());
        assertEquals("no_access", noAccess.reason());
    }

    @Test
    void unexpectedScreenOrUnpauseMidProbeStopsAndCloses() {
        MenuProbeRoutine r = new MenuProbeRoutine();
        FakeAccess a = new FakeAccess();
        r.start("QUESTS", a);
        a.screen = new MenuScanner.ScreenReading("Bank", List.of());
        MenuProbeRoutine.Outcome wrong = r.tick(a);
        assertTrue(wrong.stopped());
        assertEquals("unexpected_screen", wrong.reason());
        assertEquals(1, a.closes);
        assertTrue(wrong.slots().isEmpty());

        MenuProbeRoutine r2 = new MenuProbeRoutine();
        FakeAccess b = new FakeAccess();
        r2.start("MINIONS", b);
        b.paused = false;
        MenuProbeRoutine.Outcome unpaused = r2.tick(b);
        assertEquals("actions_not_paused", unpaused.reason());
        assertEquals(1, b.closes);
    }

    @Test
    void closeWaitIsBoundedAndReportsStoppedIfGameNeverCloses() {
        MenuProbeRoutine r = new MenuProbeRoutine();
        FakeAccess a = new FakeAccess() {
            @Override public boolean isScreenClosed() { return false; }
        };
        r.start("GARDEN", a);
        a.screen = new MenuScanner.ScreenReading("Garden", List.of());
        assertEquals(MenuProbeRoutine.State.CLOSING, r.tick(a).state());
        MenuProbeRoutine.Outcome last = null;
        for (int i = 0; i < 21; i++) {
            last = r.tick(a);
        }
        assertEquals(MenuProbeRoutine.State.STOPPED, last.state());
        assertEquals("close_timeout", last.reason());
        assertFalse(last.done());
        assertTrue(last.stopped());
        assertEquals(1, a.closes, "close is requested only once; the access owns actual screen closing");
    }
}
