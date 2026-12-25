package io.github.bogdanvelicu.kelpie.agent.memory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JournalStoreTest {
    private static final ZoneId SG = ZoneId.of("Asia/Singapore");

    @TempDir
    Path temp;

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }

    @Test
    void appendReplayRestartLastNAndProfileContinuityAfterCompaction() throws Exception {
        Path dir = temp.resolve("memory");
        JournalStore s = JournalStore.open(dir, SG);
        Instant t = Instant.parse("2026-12-25T10:00:00Z");
        EventCodec.Event start = s.append(EventCodec.Type.SESSION_START, t, map("sessionId", "s1"));
        s.append(EventCodec.Type.GOAL_SELECTED, t.plusSeconds(1), map("goal", "wheat milestone", "reason", "low risk"));
        s.append(EventCodec.Type.GOAL_REJECTED, t.plusSeconds(2), map("goal", "dungeon carry", "reason", "risky"));
        s.append(EventCodec.Type.ACTION_SUMMARY, t.plusSeconds(3), map("summary", "walked to barn",
                "moodDrive", map("curiosity", 0.7, "energy", 0.8),
                "travelPace", map("paceMultiplier", 1.08),
                "routeCalibrations", map("hubToBarnTicks", 320),
                "budget", map("monthlySpendUsd", 0.42, "monthlyCapUsd", 5.0),
                "playbookRef", "wheat-v1"));
        s.append(EventCodec.Type.PLAYBOOK_SAVED, t.plusSeconds(4), map("ref", "wheat-v1"));
        s.append(EventCodec.Type.SNAPSHOT_REF, t.plusSeconds(5), map("snapshotRef", "snap-001", "ledgerRef", "ledger-001"));
        s.append(EventCodec.Type.TRADE, t.plusSeconds(6), map("ledgerRef", "ledger-002", "budget", map("monthlySpendUsd", 0.5)));
        s.append(EventCodec.Type.UPGRADE_DECISION, t.plusSeconds(7), map("decision", "save for wheat minion"));
        s.append(EventCodec.Type.SAFETY_INCIDENT, t.plusSeconds(8), map("summary", "paused near void"));
        s.append(EventCodec.Type.USER_APPROVAL, t.plusSeconds(9), map("summary", "approved test plan"));
        s.append(EventCodec.Type.NEXT_NOTE, t.plusSeconds(10), map("note", "check storage chests next session"));
        s.append(EventCodec.Type.SESSION_END, t.plusSeconds(11), map("sessionId", "s1", "summary", "first session", "events", 12));
        assertEquals(12, s.replay().size());
        assertEquals(64, start.checksum().length());
        assertEquals(start.seq() + 1, s.replay().get(1).seq());
        assertEquals(List.of(EventCodec.Type.NEXT_NOTE, EventCodec.Type.SESSION_END),
                s.last(2).stream().map(EventCodec.Event::type).toList());
        assertTrue(s.last(0).isEmpty());

        JournalStore reopened = JournalStore.open(dir, SG);
        assertEquals(12, reopened.replay().size());
        assertEquals(start.checksum(), reopened.replay().get(0).checksum());
        assertEquals(12, reopened.state().lastSequence);

        Compactor.Compaction compaction = reopened.compact();
        assertEquals(1, compaction.journals().size());
        assertTrue(compaction.journals().containsKey("2026-12-25"));
        assertEquals(12, compaction.profile().lastSequence);
        assertEquals(1, compaction.profile().sessions.size());
        assertEquals("first session", compaction.profile().sessions.get(0).summary());
        assertEquals(2, compaction.profile().goalHistory.size());
        assertEquals(List.of("wheat-v1"), compaction.profile().playbookRefs);
        assertEquals("wheat-v1", compaction.profile().lastPlaybookRef);
        assertEquals(0.5, ((Number) compaction.profile().budget.get("monthlySpendUsd")).doubleValue(), 0.0001);
        assertEquals(1.08, ((Number) compaction.profile().travelPace.get("paceMultiplier")).doubleValue(), 0.0001);
        assertEquals(0.7, ((Number) compaction.profile().moodDrive.get("curiosity")).doubleValue(), 0.0001);
        assertEquals("check storage chests next session", compaction.profile().nextNote);
        assertEquals("snap-001", compaction.profile().latestSnapshotRef);
        assertTrue(compaction.profile().spendLedgerRefs.contains("ledger-001"));
        assertTrue(compaction.profile().spendLedgerRefs.contains("ledger-002"));

        JournalStore afterRestart = JournalStore.open(dir, SG);
        assertEquals("wheat-v1", afterRestart.state().lastPlaybookRef);
        assertEquals("check storage chests next session", afterRestart.state().nextNote);
        assertEquals(0.5, ((Number) afterRestart.state().budget.get("monthlySpendUsd")).doubleValue(), 0.0001);
        assertEquals(12, afterRestart.replay().size(), "compaction never truncates append-only events");
        afterRestart.append(EventCodec.Type.NEXT_NOTE, t.plusSeconds(12), map("note", "after restart"));
        assertEquals(13, JournalStore.open(dir, SG).last(1).get(0).seq());
        for (Path f : Files.walk(dir).filter(Files::isRegularFile).toList()) {
            assertFalse(f.getFileName().toString().endsWith(".tmp"), "no temp file left behind: " + f);
        }
    }

    @Test
    void tornTailIsRecoveredPreservedAndNewEventsAppendCleanly() throws Exception {
        Path dir = temp.resolve("memory");
        JournalStore s = JournalStore.open(dir, SG);
        Instant t = Instant.parse("2026-12-25T12:00:00Z");
        s.append(EventCodec.Type.SESSION_START, t, map("sessionId", "s1"));
        s.append(EventCodec.Type.SESSION_END, t.plusSeconds(1), map("sessionId", "s1", "summary", "ok"));
        String torn = "{\"v\":1,\"seq\":3,\"id\":\"partial\",\"at\":\"2026-12-25T12:00:02Z\",\"type\":\"NEXT_NO";
        Files.writeString(dir.resolve("events.jsonl"), torn, StandardCharsets.UTF_8, StandardOpenOption.APPEND);

        JournalStore recovered = JournalStore.open(dir, SG);
        assertEquals(2, recovered.replay().size());
        Path corruptDir = dir.resolve("corrupt");
        assertEquals(1, Files.list(corruptDir).count());
        Path backup = Files.list(corruptDir).findFirst().orElseThrow();
        assertEquals(torn, Files.readString(backup, StandardCharsets.UTF_8));
        assertFalse(Files.readString(dir.resolve("events.jsonl")).contains("partial"));
        EventCodec.Event next = recovered.append(EventCodec.Type.NEXT_NOTE, t.plusSeconds(3), map("note", "after crash"));
        assertEquals(3, next.seq());
        assertEquals(3, JournalStore.open(dir, SG).replay().size());
    }

    @Test
    void checksumTamperIsRejectedAndDoesNotEraseEarlierGoodRecords() throws Exception {
        Path dir = temp.resolve("memory");
        JournalStore s = JournalStore.open(dir, SG);
        Instant t = Instant.parse("2026-12-25T12:00:00Z");
        EventCodec.Event good = s.append(EventCodec.Type.GOAL_SELECTED, t, map("goal", "farm wheat"));
        String tampered = EventCodec.encodeLine(good).replace("farm wheat", "farm diamond");
        assertThrows(IOException.class, () -> EventCodec.decodeLine(tampered));
        Files.writeString(dir.resolve("events.jsonl"), tampered + "\n", StandardCharsets.UTF_8,
                StandardOpenOption.TRUNCATE_EXISTING);
        JournalStore recovered = JournalStore.open(dir, SG);
        assertTrue(recovered.replay().isEmpty(), "tampered first line must not be trusted");
        assertTrue(Files.exists(dir.resolve("corrupt")));
    }

    @Test
    void compactionUsesAsiaSingaporeDateBoundariesAndIsIdempotent() throws Exception {
        Path dir = temp.resolve("memory");
        JournalStore s = JournalStore.open(dir, SG);
        s.append(EventCodec.Type.GOAL_SELECTED, Instant.parse("2026-12-25T15:59:59Z"), map("goal", "before midnight"));
        s.append(EventCodec.Type.GOAL_SELECTED, Instant.parse("2026-12-25T16:00:00Z"), map("goal", "after midnight"));
        Compactor.Compaction c = s.compact();
        assertEquals(List.of("2026-12-25", "2026-12-26"), c.journals().keySet().stream().toList());
        assertEquals(1, c.journals().get("2026-12-25").eventCount());
        assertEquals(1, c.journals().get("2026-12-26").eventCount());
        assertTrue(Files.exists(dir.resolve("journals/2026-12-25.json")));
        assertTrue(Files.exists(dir.resolve("journals/2026-12-26.json")));
        String human = Files.readString(dir.resolve("journals/2026-12-25.txt"));
        assertTrue(human.contains("2026-12-25: 1 events"));
        assertTrue(human.contains("before midnight"));
        assertTrue(Files.exists(dir.resolve("snapshots/latest.json")));
        String firstProfile = Files.readString(dir.resolve("profile.json"));
        String firstJournal = Files.readString(dir.resolve("journals/2026-12-25.json"));
        s.compact();
        assertEquals(firstProfile, Files.readString(dir.resolve("profile.json")), "recompaction without new events is stable");
        assertEquals(firstJournal, Files.readString(dir.resolve("journals/2026-12-25.json")));
        assertEquals(2, s.replay().size());
        assertFalse(Files.exists(dir.resolve("profile.json.tmp")));
    }

    @Test
    void secretsAndPlayerNamesAreRedactedBeforeWriteAndInDerivedSnapshots() throws Exception {
        Path dir = temp.resolve("memory");
        JournalStore s = JournalStore.open(dir, SG);
        Instant t = Instant.parse("2026-12-25T12:00:00Z");
        s.append(EventCodec.Type.ACTION_SUMMARY, t, map(
                "summary", "use sk-live-abcdef123456 for alice@example.com Authorization: Bearer abc.def-ghi token=xyz987",
                "player", "Alice", "playerName", "Bob", "apiKey", "sk-raw-secret", "note", "password: hunter2"));
        s.append(EventCodec.Type.CHAT_AGGREGATE, t.plusSeconds(1), map("summary", "aggregate ok", "username", "Carol"));
        s.compact();
        for (Path f : List.of(dir.resolve("events.jsonl"), dir.resolve("profile.json"), dir.resolve("snapshots/latest.json"))) {
            String text = Files.readString(f, StandardCharsets.UTF_8);
            assertFalse(text.contains("sk-live"), f + " leaked API key");
            assertFalse(text.contains("sk-raw"), f + " leaked apiKey field");
            assertFalse(text.contains("alice@example.com"), f + " leaked email");
            assertFalse(text.contains("hunter2"), f + " leaked password");
            assertFalse(text.contains("Alice"), f + " leaked player key");
            assertFalse(text.contains("Carol"), f + " leaked username key");
            assertFalse(text.contains("abc.def-ghi"), f + " leaked bearer token");
            assertTrue(text.contains("[redacted]"));
        }
        assertTrue(Files.readString(dir.resolve("events.jsonl")).contains("use [redacted]"));
        assertEquals("[redacted]", s.replay().get(0).data().get("player"));
    }

    @Test
    void legacyV0JournalIsMigratedToChecksummedV1WithBackup() throws Exception {
        Path dir = temp.resolve("memory");
        Files.createDirectories(dir);
        String v0 = "{\"seq\":1,\"at\":\"2026-12-25T10:00:00Z\",\"type\":\"GOAL_SELECTED\",\"data\":{\"goal\":\"legacy farm\"}}";
        Files.writeString(dir.resolve("events.jsonl"), v0 + "\n", StandardCharsets.UTF_8);
        JournalStore s = JournalStore.open(dir, SG);
        assertEquals(1, s.replay().size());
        EventCodec.Event migrated = s.replay().get(0);
        assertEquals(1, migrated.schemaVersion());
        assertEquals("legacy farm", migrated.data().get("goal"));
        assertEquals(64, migrated.checksum().length());
        assertTrue(Files.exists(dir.resolve("events.v0.bak")));
        assertTrue(Files.readString(dir.resolve("events.jsonl")).contains("\"v\":1"));
        s.append(EventCodec.Type.NEXT_NOTE, Instant.parse("2026-12-25T10:01:00Z"), map("note", "continue"));
        Compactor.Compaction c = s.compact();
        assertNotNull(c.journals().get("2026-12-25"));
        assertEquals(2, c.journals().get("2026-12-25").eventCount());
    }
}
