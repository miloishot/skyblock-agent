package io.github.bogdanvelicu.kelpie.agent.memory;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Live-session facade over {@link JournalStore}. Pure and testable: callers pass instants; no Minecraft types.
 * A session spans module enable through stop/disable; compaction happens on session end so a crash still replays from
 * the append-only events file.
 */
public final class SessionJournal {
    private final JournalStore store;
    private String sessionId = "";
    private boolean active;

    public SessionJournal(JournalStore store) {
        this.store = store;
    }

    public static SessionJournal open(Path memoryDir, ZoneId zone) throws IOException {
        return new SessionJournal(JournalStore.open(memoryDir, zone));
    }

    public JournalStore store() {
        return store;
    }

    public boolean active() {
        return active;
    }

    public String sessionId() {
        return sessionId;
    }

    /** Begin a new session if one is not already active. Returns the event, or null when already active. */
    public synchronized EventCodec.Event start(Instant at, String note) {
        if (active) {
            return null;
        }
        Instant now = at == null ? Instant.now() : at;
        sessionId = UUID.randomUUID().toString();
        active = true;
        try {
            return store.append(EventCodec.Type.SESSION_START, now,
                    data("sessionId", sessionId, "summary", note == null ? "" : note));
        } catch (IOException e) {
            active = false;
            return null;
        }
    }

    public synchronized EventCodec.Event goal(Instant at, String goal, boolean selected, String reason) {
        if (!active) return null;
        try {
            return store.append(selected ? EventCodec.Type.GOAL_SELECTED : EventCodec.Type.GOAL_REJECTED,
                    at, data("sessionId", sessionId, "goal", goal, "reason", reason == null ? "" : reason));
        } catch (IOException e) {
            return null;
        }
    }

    public synchronized EventCodec.Event action(Instant at, String summary, Map<String, Object> extras) {
        if (!active) return null;
        Map<String, Object> d = extras == null ? new LinkedHashMap<>() : new LinkedHashMap<>(extras);
        d.put("sessionId", sessionId);
        d.put("summary", summary == null ? "" : summary);
        try {
            return store.append(EventCodec.Type.ACTION_SUMMARY, at, d);
        } catch (IOException e) {
            return null;
        }
    }

    public synchronized EventCodec.Event incident(Instant at, String code, String detail) {
        if (!active) return null;
        try {
            return store.append(EventCodec.Type.SAFETY_INCIDENT, at,
                    data("sessionId", sessionId, "summary", code + ": " + (detail == null ? "" : detail)));
        } catch (IOException e) {
            return null;
        }
    }

    public synchronized EventCodec.Event nextNote(Instant at, String note) {
        if (!active) return null;
        try {
            return store.append(EventCodec.Type.NEXT_NOTE, at, data("sessionId", sessionId, "note", note == null ? "" : note));
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * End the current session, optionally recording a safety incident first, then compact. Idempotent; best-effort so a
     * disk failure never blocks the safety stop path.
     */
    public synchronized void stop(Instant at, String summary, String incidentCode, String incidentDetail) {
        if (!active) return;
        Instant now = at == null ? Instant.now() : at;
        if (incidentCode != null && !incidentCode.isBlank()) {
            incident(now, incidentCode, incidentDetail);
        }
        try {
            store.append(EventCodec.Type.SESSION_END, now, data("sessionId", sessionId, "summary",
                    summary == null ? "" : summary, "events", store.last(2000).size()));
            try {
                store.compact();
            } catch (IOException ignored) {
                // append-only events remain the durable source; compact() can run again next start/stop.
            }
        } catch (IOException ignored) {
            // Never let diagnostics interfere with stopping inputs.
        } finally {
            active = false;
        }
    }

    private static Map<String, Object> data(Object... kv) {
        Map<String, Object> d = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) d.put(String.valueOf(kv[i]), kv[i + 1]);
        return d;
    }
}
