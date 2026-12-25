package io.github.bogdanvelicu.kelpie.agent.core;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgentControllerTest {
    private static final Instant T0 = Instant.parse("2026-12-25T10:00:00Z");

    @Test
    void startsOffAndArmsOnlyWhenEnabled() {
        AgentController c = new AgentController(new MutableClock(T0));
        assertEquals(RunState.OFF, c.state());
        assertFalse(c.isActive());
        assertFalse(c.canActuate());
        assertNull(c.lastStop());
        assertFalse(c.beginScan());

        assertTrue(c.enable());
        assertEquals(RunState.IDLE, c.state());
        assertFalse(c.isActive());
        assertFalse(c.canActuate());
        assertFalse(c.enable(), "a second enable must not reset an armed controller");
    }

    @Test
    void requiresExactForwardTransitionsAndCompletesToIdle() {
        AgentController c = new AgentController(new MutableClock(T0));
        c.enable();
        assertFalse(c.beginPlanning());
        assertFalse(c.beginRunning());
        assertFalse(c.complete("nothing was running"));

        assertTrue(c.beginScan());
        assertFalse(c.beginScan());
        assertFalse(c.beginRunning());
        assertFalse(c.complete("scan is not a run"));
        assertEquals(RunState.SCANNING, c.state());

        assertTrue(c.beginPlanning());
        assertFalse(c.beginScan());
        assertFalse(c.beginPlanning());
        assertTrue(c.beginRunning());
        assertTrue(c.canActuate());
        assertEquals(RunState.RUNNING, c.state());

        assertTrue(c.complete("Debug walk arrived"));
        assertEquals(RunState.IDLE, c.state());
        assertFalse(c.canActuate());
        assertNull(c.lastStop(), "normal completion is not a stop");
        assertEquals("Debug walk arrived", c.statusNote());
        assertFalse(c.complete("again"));
    }

    @Test
    void onlyRunningAllowsActuation() {
        for (RunState state : RunState.values()) {
            AgentController c = controllerIn(state);
            assertEquals(state, c.state(), "setup for " + state);
            assertEquals(state == RunState.RUNNING, c.canActuate(), "canActuate in " + state);
        }
    }

    @Test
    void pauseIsAllowedFromEveryActiveStateAndBlocksProgressUntilCleared() {
        for (RunState active : new RunState[]{RunState.SCANNING, RunState.PLANNING, RunState.RUNNING}) {
            AgentController c = controllerIn(active);
            assertTrue(c.pause("ambiguous screen"), "pause from " + active);
            assertEquals(RunState.PAUSED_NEEDS_USER, c.state());
            assertFalse(c.isActive());
            assertFalse(c.canActuate());
            assertFalse(c.pause("again"));
            assertFalse(c.beginPlanning());
            assertFalse(c.beginRunning());
            assertFalse(c.complete("still paused"));
            assertTrue(c.resumeFromPause());
            assertEquals(RunState.IDLE, c.state());
            assertFalse(c.resumeFromPause());
        }
        for (RunState inactive : new RunState[]{RunState.OFF, RunState.IDLE, RunState.PAUSED_NEEDS_USER, RunState.STOPPED}) {
            assertFalse(controllerIn(inactive).pause("not active"), "pause in " + inactive);
        }
    }

    @Test
    void stopWinsFromEveryStateAndFirstReasonIsIdempotent() {
        for (RunState state : RunState.values()) {
            MutableClock clock = new MutableClock(T0);
            AgentController c = controllerIn(state, clock);
            StopReason first = c.stop(StopCode.ROUTINE_FAILED, Severity.WARNING, "boom " + state);
            // STOPPED arrives with the setup stop already recorded; stop is idempotent and keeps that first reason.
            StopCode expectedCode = state == RunState.STOPPED ? StopCode.USER_STOPPED : StopCode.ROUTINE_FAILED;
            Severity expectedSeverity = state == RunState.STOPPED ? Severity.INFO : Severity.WARNING;
            String expectedDetail = state == RunState.STOPPED ? "setup stop" : "boom " + state;
            assertEquals(RunState.STOPPED, c.state());
            assertEquals(expectedCode, first.code());
            assertEquals(expectedSeverity, first.severity());
            assertEquals(expectedDetail, first.detail());
            assertEquals(T0, first.at());
            assertEquals(T0.toEpochMilli(), c.stateSinceMillis());
            assertFalse(c.isActive());
            assertFalse(c.canActuate());
            assertFalse(c.beginScan());
            assertFalse(c.beginRunning());
            assertFalse(c.complete("late"));

            clock.advanceMillis(5_000);
            StopReason second = c.stop(StopCode.PANIC_KEY, Severity.CRITICAL, "second reason must not overwrite");
            assertSame(first, second);
            assertEquals(RunState.STOPPED, c.state());
            assertEquals(T0.toEpochMilli(), c.stateSinceMillis(), "idempotent stop must not move its timestamp");
        }
    }

    @Test
    void stopUsesClockAndReplacesBlankDetailWithCode() {
        MutableClock clock = new MutableClock(T0);
        AgentController c = new AgentController(clock);
        c.enable();
        clock.advanceMillis(125);
        StopReason r = c.stop(StopCode.PANIC_KEY, Severity.CRITICAL, "   ");
        assertEquals(T0.plusMillis(125), r.at());
        assertEquals(StopCode.PANIC_KEY.name(), r.detail());
        assertEquals(r.at().toEpochMilli(), c.stateSinceMillis());
    }

    @Test
    void disableIsTerminalForTheRunAndReenableStartsFresh() {
        AgentController c = controllerIn(RunState.RUNNING);
        c.stop(StopCode.PANIC_KEY, Severity.CRITICAL, "panic");
        assertNotNull(c.lastStop());
        assertTrue(c.disable());
        assertEquals(RunState.OFF, c.state());
        assertNull(c.lastStop());
        assertEquals("Disabled", c.statusNote());
        assertFalse(c.disable());
        assertFalse(c.beginScan());

        assertTrue(c.enable());
        assertEquals(RunState.IDLE, c.state());
        assertNull(c.lastStop());
        assertEquals("Ready", c.statusNote());
    }

    @Test
    void stateChangesUseTheInjectedClock() {
        MutableClock clock = new MutableClock(T0);
        AgentController c = new AgentController(clock);
        c.enable();
        assertEquals(T0.toEpochMilli(), c.stateSinceMillis());
        clock.advanceMillis(150);
        c.beginScan();
        long scanAt = T0.toEpochMilli() + 150;
        assertEquals(scanAt, c.stateSinceMillis());
        assertEquals("Scanning account/world", c.statusNote());
        clock.advanceMillis(50);
        c.pause("needs a human");
        assertEquals(scanAt + 50, c.stateSinceMillis());
        assertEquals("needs a human", c.statusNote());
        clock.advanceMillis(25);
        c.resumeFromPause();
        assertEquals(scanAt + 75, c.stateSinceMillis());
        assertTrue(c.statusNote().contains("ready"));
    }

    private static AgentController controllerIn(RunState state) {
        return controllerIn(state, new MutableClock(T0));
    }

    private static AgentController controllerIn(RunState state, MutableClock clock) {
        AgentController c = new AgentController(clock);
        switch (state) {
            case OFF -> {
            }
            case IDLE -> assertTrue(c.enable());
            case SCANNING -> {
                assertTrue(c.enable());
                assertTrue(c.beginScan());
            }
            case PLANNING -> {
                assertTrue(c.enable());
                assertTrue(c.beginScan());
                assertTrue(c.beginPlanning());
            }
            case RUNNING -> {
                assertTrue(c.enable());
                assertTrue(c.beginScan());
                assertTrue(c.beginPlanning());
                assertTrue(c.beginRunning());
            }
            case PAUSED_NEEDS_USER -> {
                assertTrue(c.enable());
                assertTrue(c.beginScan());
                assertTrue(c.pause("setup pause"));
            }
            case STOPPED -> {
                assertTrue(c.enable());
                c.stop(StopCode.USER_STOPPED, Severity.INFO, "setup stop");
            }
        }
        return c;
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        private MutableClock(Instant start) {
            this.now = start;
        }

        private void advanceMillis(long millis) {
            now = now.plusMillis(millis);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
