package io.github.bogdanvelicu.kelpie.agent.memory;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Pure deterministic compaction of verified events into per-local-day human summaries and the latest ProfileState.
 * The original events.jsonl is never replaced here, so durability does not depend on a compaction succeeding.
 */
public final class Compactor {
    private Compactor() {
    }

    public record DailyEntry(long seq, String at, String type, String summary) {
    }

    public record DailyJournal(int schemaVersion, String date, int eventCount, Map<String, Integer> counts,
                               List<DailyEntry> entries) {
        public String humanReadableSummary() {
            StringBuilder b = new StringBuilder(date).append(": ").append(eventCount).append(" events");
            counts.forEach((k, v) -> b.append(", ").append(k).append('=').append(v));
            for (DailyEntry e : entries) {
                if (!e.summary().isBlank()) {
                    b.append("\n- ").append(e.at()).append(' ').append(e.type()).append(": ").append(e.summary());
                }
            }
            return b.toString();
        }
    }

    public record Compaction(Map<String, DailyJournal> journals, ProfileState profile) {
    }

    public static Compaction compact(List<EventCodec.Event> events, ZoneId zone) {
        ProfileState state = new ProfileState();
        Map<String, List<DailyEntry>> entriesByDate = new TreeMap<>();
        for (EventCodec.Event e : events) {
            if (e == null || e.type() == null || e.at() == null) {
                continue;
            }
            String date = e.at().atZone(zone).toLocalDate().toString();
            entriesByDate.computeIfAbsent(date, k -> new ArrayList<>())
                    .add(new DailyEntry(e.seq(), e.at().toString(), e.type().name(), summary(e)));
            apply(state, e);
        }
        Map<String, DailyJournal> journals = new LinkedHashMap<>();
        for (Map.Entry<String, List<DailyEntry>> day : entriesByDate.entrySet()) {
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (DailyEntry e : day.getValue()) {
                counts.merge(e.type(), 1, Integer::sum);
            }
            journals.put(day.getKey(), new DailyJournal(1, day.getKey(), day.getValue().size(), counts, List.copyOf(day.getValue())));
        }
        return new Compaction(journals, state);
    }

    private static String summary(EventCodec.Event e) {
        Map<String, Object> d = e.data();
        for (String key : List.of("summary", "goal", "note", "reason", "decision", "ref", "detail")) {
            Object v = d.get(key);
            if (v != null && !String.valueOf(v).isBlank()) {
                return String.valueOf(v);
            }
        }
        return d.toString();
    }

    @SuppressWarnings("unchecked")
    private static void apply(ProfileState s, EventCodec.Event e) {
        Map<String, Object> d = e.data();
        s.lastSequence = Math.max(s.lastSequence, e.seq());
        s.lastEventAt = e.at().toString();
        switch (e.type()) {
            case SESSION_START -> {
                s.currentSessionId = str(d, "sessionId", "session-" + e.seq());
                s.currentSessionStartedAt = e.at().toString();
            }
            case SESSION_END -> {
                String id = str(d, "sessionId", s.currentSessionId.isBlank() ? "session-" + e.seq() : s.currentSessionId);
                String started = s.currentSessionId.equals(id) && !s.currentSessionStartedAt.isBlank()
                        ? s.currentSessionStartedAt : e.at().toString();
                s.sessions.add(new SessionRecord(id, started, e.at().toString(), str(d, "summary", ""),
                        number(d.get("events"))));
                s.currentSessionId = "";
                s.currentSessionStartedAt = "";
            }
            case SNAPSHOT_REF -> {
                s.latestSnapshotRef = str(d, "snapshotRef", e.id());
                String ledger = str(d, "ledgerRef", "");
                if (!ledger.isBlank()) addUnique(s.spendLedgerRefs, ledger);
            }
            case GOAL_SELECTED, GOAL_REJECTED -> rememberGoal(s, d, e.at(), e.type() == EventCodec.Type.GOAL_SELECTED);
            case ACTION_SUMMARY -> {
                s.lastActionSummary = str(d, "summary", s.lastActionSummary);
                mergeMap(s.moodDrive, d.get("moodDrive"));
                mergeMap(s.travelPace, d.get("travelPace"));
                mergeMap(s.routeCalibrations, d.get("routeCalibrations"));
                mergeMap(s.budget, d.get("budget"));
                if (d.get("playbookRef") instanceof String ref && !ref.isBlank()) addUnique(s.playbookRefs, ref);
            }
            case UPGRADE_DECISION -> addBounded(s.upgradeReasoning, e.at() + " " + summary(e), 100);
            case PLAYBOOK_SAVED -> {
                String ref = str(d, "ref", str(d, "playbookRef", ""));
                if (!ref.isBlank()) addUnique(s.playbookRefs, ref);
                if (!ref.isBlank()) s.lastPlaybookRef = ref;
            }
            case PLAYBOOK_LOADED -> {
                String ref = str(d, "ref", str(d, "playbookRef", ""));
                if (!ref.isBlank()) s.lastPlaybookRef = ref;
            }
            case MARKET_DECISION, TRADE -> {
                s.marketDecisions.put(e.at().toString() + "#" + e.seq(), new LinkedHashMap<>(d));
                String ledger = str(d, "ledgerRef", "");
                if (!ledger.isBlank()) addUnique(s.spendLedgerRefs, ledger);
                mergeMap(s.budget, d.get("budget"));
            }
            case CHAT_AGGREGATE -> s.chatSummary = str(d, "summary", s.chatSummary);
            case SAFETY_INCIDENT -> addBounded(s.safetyIncidents, e.at() + " " + summary(e), 100);
            case USER_APPROVAL -> addBounded(s.approvals, e.at() + " " + summary(e), 100);
            case NEXT_NOTE -> s.nextNote = str(d, "note", str(d, "summary", ""));
        }
    }

    private static void rememberGoal(ProfileState s, Map<String, Object> d, Instant at, boolean selected) {
        String goal = str(d, "goal", "(unnamed)");
        String reason = str(d, "reason", "");
        for (int i = s.goalHistory.size() - 1; i >= 0; i--) {
            GoalMemory g = s.goalHistory.get(i);
            if (g.goal().equals(goal)) {
                s.goalHistory.set(i, new GoalMemory(goal, selected ? "SELECTED" : "REJECTED", reason, at.toString(),
                        g.selected() + (selected ? 1 : 0), g.rejected() + (selected ? 0 : 1)));
                return;
            }
        }
        s.goalHistory.add(new GoalMemory(goal, selected ? "SELECTED" : "REJECTED", reason, at.toString(),
                selected ? 1 : 0, selected ? 0 : 1));
        while (s.goalHistory.size() > 50) s.goalHistory.remove(0);
    }

    @SuppressWarnings("unchecked")
    private static void mergeMap(Map<String, Object> into, Object value) {
        if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> e : map.entrySet()) {
                Object v = e.getValue();
                if (v instanceof Map<?, ?> nested) {
                    Map<String, Object> copy = new LinkedHashMap<>();
                    nested.forEach((k, val) -> copy.put(String.valueOf(k), val));
                    into.put(String.valueOf(e.getKey()), copy);
                } else {
                    into.put(String.valueOf(e.getKey()), v);
                }
            }
        }
    }

    private static void addUnique(List<String> list, String value) {
        if (!list.contains(value)) list.add(value);
    }

    private static void addBounded(List<String> list, String value, int max) {
        list.add(value);
        while (list.size() > max) list.remove(0);
    }

    private static String str(Map<String, Object> d, String key, String fallback) {
        Object v = d.get(key);
        return v == null ? fallback : String.valueOf(v);
    }

    private static int number(Object v) {
        return v instanceof Number n ? n.intValue() : 0;
    }
}
