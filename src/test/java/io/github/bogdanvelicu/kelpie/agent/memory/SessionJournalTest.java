package io.github.bogdanvelicu.kelpie.agent.memory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionJournalTest {
    private static final ZoneId SG = ZoneId.of("Asia/Singapore");

    @TempDir
    Path temp;

    @Test
    void liveSessionFacadeRecordsGoalActionsStopAndSurvivesRestart() throws Exception {
        Path dir = temp.resolve("memory");
        SessionJournal live = SessionJournal.open(dir, SG);
        Instant t = Instant.parse("2026-12-25T12:00:00Z");
        EventCodec.Event opened = live.start(t, "SkyAgent module enabled");
        assertNotNull(opened);
        assertTrue(live.active());
        assertNotNull(live.sessionId());
        assertNull(live.start(t.plusSeconds(1), "duplicate"), "second start must not open another session");
        assertNotNull(live.goal(t.plusSeconds(2), "debug_walk:(-8,-60,3)", true, "user requested debug walk"));
        assertNotNull(live.goal(t.plusSeconds(3), "dungeon carry", false, "too risky"));
        assertNotNull(live.action(t.plusSeconds(4), "debug walk arrived", Map.of(
                "outcome", "ARRIVED", "budget", Map.of("monthlySpendUsd", 0.25),
                "travelPace", Map.of("paceMultiplier", 1.05), "moodDrive", Map.of("curiosity", 0.8),
                "playbookRef", "debug-walk-v1")));
        assertNotNull(live.nextNote(t.plusSeconds(5), "try a longer path next session"));
        live.stop(t.plusSeconds(6), "Stopped: smoke panic path", "PANIC_KEY", "smoke panic path");
        assertFalse(live.active());
        live.stop(t.plusSeconds(7), "duplicate stop", "PANIC_KEY", "duplicate");

        JournalStore store = JournalStore.open(dir, SG);
        List<EventCodec.Event> events = store.replay();
        assertEquals(List.of(EventCodec.Type.SESSION_START, EventCodec.Type.GOAL_SELECTED,
                EventCodec.Type.GOAL_REJECTED, EventCodec.Type.ACTION_SUMMARY, EventCodec.Type.NEXT_NOTE,
                EventCodec.Type.SAFETY_INCIDENT, EventCodec.Type.SESSION_END),
                events.stream().map(EventCodec.Event::type).toList());
        ProfileState state = store.state();
        assertEquals(1, state.sessions.size());
        assertEquals("Stopped: smoke panic path", state.sessions.get(0).summary());
        assertEquals(2, state.goalHistory.size());
        assertEquals("debug walk arrived", state.lastActionSummary);
        assertEquals(0.25, ((Number) state.budget.get("monthlySpendUsd")).doubleValue(), 0.0001);
        assertEquals(1.05, ((Number) state.travelPace.get("paceMultiplier")).doubleValue(), 0.0001);
        assertEquals(0.8, ((Number) state.moodDrive.get("curiosity")).doubleValue(), 0.0001);
        assertTrue(state.playbookRefs.contains("debug-walk-v1"));
        assertEquals("try a longer path next session", state.nextNote);
        assertTrue(state.safetyIncidents.get(0).contains("PANIC_KEY: smoke panic path"));

        SessionJournal restarted = new SessionJournal(JournalStore.open(dir, SG));
        assertFalse(restarted.active());
        assertNotNull(restarted.start(t.plusSeconds(8), "second session"));
        assertEquals(8, restarted.store().last(1).get(0).seq());
        restarted.stop(t.plusSeconds(9), "module disabled", null, null);
        assertFalse(restarted.active());
    }

    @Test
    void normalDisableEndsWithoutIncidentAndNonActiveCallsAreIgnored() throws Exception {
        SessionJournal live = SessionJournal.open(temp.resolve("memory"), SG);
        Instant t = Instant.parse("2026-12-25T12:00:00Z");
        assertNull(live.action(t, "before start", Map.of()), "actions before start must not create a session");
        live.stop(t, "nothing", "PANIC_KEY", "none");
        assertFalse(live.active());
        live.start(t, "enabled");
        live.action(t.plusSeconds(1), "debug walk started", Map.of("target", "(-8,-60,3)"));
        live.stop(t.plusSeconds(2), "module disabled", null, null);
        List<EventCodec.Type> types = live.store().replay().stream().map(EventCodec.Event::type).toList();
        assertEquals(List.of(EventCodec.Type.SESSION_START, EventCodec.Type.ACTION_SUMMARY,
                EventCodec.Type.SESSION_END), types);
        assertTrue(live.store().state().safetyIncidents.isEmpty());
        assertEquals("module disabled", live.store().state().sessions.get(0).summary());
    }

    @Test
    void accidentalSecretsInLiveSummariesNeverReachJournalOrSnapshot() throws Exception {
        Path dir = temp.resolve("memory");
        SessionJournal live = SessionJournal.open(dir, SG);
        Instant t = Instant.parse("2026-12-25T12:00:00Z");
        live.start(t, "enabled");
        live.action(t.plusSeconds(1), "token=topsecret123 api sk-abcdef123456 user alice@example.com", Map.of());
        live.incident(t.plusSeconds(2), "SAFETY", "Bearer verysecret");
        live.stop(t.plusSeconds(3), "done", null, null);
        for (Path f : List.of(dir.resolve("events.jsonl"), dir.resolve("profile.json"), dir.resolve("snapshots/latest.json"))) {
            String s = Files.readString(f, StandardCharsets.UTF_8);
            assertFalse(s.contains("topsecret123"), f.toString());
            assertFalse(s.contains("sk-abcdef"), f.toString());
            assertFalse(s.contains("alice@example.com"), f.toString());
            assertFalse(s.contains("verysecret"), f.toString());
            assertTrue(s.contains("[redacted]"));
        }
    }
}
