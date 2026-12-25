package io.github.bogdanvelicu.kelpie.agent.memory;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * JSONL event codec with schema version, checksum and hard secret/player-name sanitation. Records are signed over
 * canonical JSON of their data so a partial/corrupt tail or edited line fails verification.
 */
public final class EventCodec {
    public static final int SCHEMA_VERSION = 1;
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final Pattern API_KEY = Pattern.compile("sk-[A-Za-z0-9_-]{6,}");
    private static final Pattern BEARER = Pattern.compile("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+");
    private static final Pattern ASSIGNED_SECRET = Pattern.compile("(?i)(api[_-]?key|token|secret|password)\\s*[:=]\\s*\\S+");
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

    private EventCodec() {
    }

    public enum Type {
        SESSION_START, SESSION_END, SNAPSHOT_REF, GOAL_SELECTED, GOAL_REJECTED, ACTION_SUMMARY, UPGRADE_DECISION,
        PLAYBOOK_SAVED, PLAYBOOK_LOADED, MARKET_DECISION, TRADE, CHAT_AGGREGATE, SAFETY_INCIDENT, USER_APPROVAL,
        NEXT_NOTE
    }

    public record Event(int schemaVersion, long seq, String id, Instant at, Type type, Map<String, Object> data,
                        String checksum) {
    }

    public static Event create(long seq, Instant at, Type type, Map<String, Object> data) {
        return create(seq, UUID.randomUUID().toString(), at, type, data);
    }

    private static Event create(long seq, String id, Instant at, Type type, Map<String, Object> data) {
        // Normalise through the same Gson tree decode used when reading, so numeric types (e.g. Integer vs Double)
        // never make a freshly written checksum fail on reopen.
        Map<String, Object> safe = dataMap(GSON.toJsonTree(sanitizeMap(data)));
        String checksum = checksum(seq, id, at, type, safe);
        return new Event(SCHEMA_VERSION, seq, id, at, type, Collections.unmodifiableMap(safe), checksum);
    }

    /** Encode one signed event as one JSON line (without trailing newline). */
    public static String encodeLine(Event event) {
        JsonObject o = new JsonObject();
        o.addProperty("v", event.schemaVersion());
        o.addProperty("seq", event.seq());
        o.addProperty("id", event.id());
        o.addProperty("at", event.at().toString());
        o.addProperty("type", event.type().name());
        o.add("data", GSON.toJsonTree(event.data()));
        o.addProperty("checksum", event.checksum());
        return GSON.toJson(o);
    }

    /** Decode and verify one checksummed v1 line. Throws IOException for malformed, tampered, or unsupported lines. */
    public static Event decodeLine(String line) throws IOException {
        try {
            JsonElement parsed = JsonParser.parseString(line);
            if (!parsed.isJsonObject()) {
                throw new IOException("Event is not a JSON object");
            }
            JsonObject o = parsed.getAsJsonObject();
            int v = o.get("v").getAsInt();
            if (v != SCHEMA_VERSION) {
                throw new IOException("Unsupported event schema v" + v);
            }
            long seq = o.get("seq").getAsLong();
            String id = o.get("id").getAsString();
            Instant at = Instant.parse(o.get("at").getAsString());
            Type type = Type.valueOf(o.get("type").getAsString());
            Map<String, Object> data = dataMap(o.get("data"));
            String checksum = o.get("checksum").getAsString();
            String expected = checksum(seq, id, at, type, data);
            if (!MessageDigest.isEqual(checksum.getBytes(StandardCharsets.UTF_8),
                    expected.getBytes(StandardCharsets.UTF_8))) {
                throw new IOException("Event checksum mismatch at seq " + seq);
            }
            return new Event(v, seq, id, at, type, Collections.unmodifiableMap(data), checksum);
        } catch (IOException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IOException("Malformed event: " + e.getMessage(), e);
        }
    }

    /** Migrate a legacy v0 line (no version/checksum) to a current signed event. */
    public static Event migrateV0Line(String legacy) throws IOException {
        try {
            JsonObject o = JsonParser.parseString(legacy).getAsJsonObject();
            if (o.has("v") && o.get("v").getAsInt() != 0) {
                throw new IOException("Not a v0 legacy event");
            }
            long seq = o.get("seq").getAsLong();
            String id = o.has("id") ? o.get("id").getAsString() : "legacy-" + seq;
            Instant at = Instant.parse(o.get("at").getAsString());
            Type type = Type.valueOf(o.get("type").getAsString());
            Map<String, Object> data = dataMap(o.get("data"));
            return create(seq, id, at, type, data);
        } catch (IOException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IOException("Malformed legacy v0 event: " + e.getMessage(), e);
        }
    }

    private static Map<String, Object> dataMap(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return new LinkedHashMap<>();
        }
        Map<String, Object> map = GSON.fromJson(element, LinkedHashMap.class);
        return map == null ? new LinkedHashMap<>() : map;
    }

    /** Deep-copy, remove credential/player-identifying keys, and redact API keys/tokens/emails inside strings. */
    public static Map<String, Object> sanitizeMap(Map<String, Object> data) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (data == null) {
            return out;
        }
        for (Map.Entry<String, Object> e : data.entrySet()) {
            out.put(String.valueOf(e.getKey()), sanitizeValue(String.valueOf(e.getKey()), e.getValue()));
        }
        return out;
    }

    private static Object sanitizeValue(String key, Object value) {
        String lower = key.toLowerCase(Locale.ROOT);
        if (lower.equals("player") || lower.equals("playername") || lower.equals("player_name")
                || lower.equals("username") || lower.equals("user") || lower.contains("apikey")
                || lower.contains("api_key") || lower.contains("token") || lower.contains("secret")
                || lower.contains("password") || lower.equals("authorization")) {
            return "[redacted]";
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> nested = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                nested.put(String.valueOf(e.getKey()), sanitizeValue(String.valueOf(e.getKey()), e.getValue()));
            }
            return nested;
        }
        if (value instanceof List<?> list) {
            List<Object> out = new ArrayList<>();
            for (Object item : list) {
                out.add(sanitizeValue(key, item));
            }
            return out;
        }
        if (value instanceof String s) {
            String redacted = BEARER.matcher(s).replaceAll("Bearer [redacted]");
            redacted = API_KEY.matcher(redacted).replaceAll("[redacted]");
            redacted = ASSIGNED_SECRET.matcher(redacted).replaceAll("$1=[redacted]");
            redacted = EMAIL.matcher(redacted).replaceAll("[redacted]");
            return redacted;
        }
        return value;
    }

    private static String checksum(long seq, String id, Instant at, Type type, Map<String, Object> data) {
        String payload = "skyagent-journal-v1\n" + seq + "\n" + id + "\n" + at + "\n" + type.name() + "\n"
                + canonical(GSON.toJsonTree(data));
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String canonical(JsonElement e) {
        if (e == null || e.isJsonNull()) {
            return "null";
        }
        if (e.isJsonObject()) {
            List<String> keys = new ArrayList<>(e.getAsJsonObject().keySet());
            Collections.sort(keys);
            StringBuilder b = new StringBuilder("{");
            boolean first = true;
            for (String k : keys) {
                if (!first) b.append(',');
                first = false;
                b.append(GSON.toJson(k)).append(':').append(canonical(e.getAsJsonObject().get(k)));
            }
            return b.append('}').toString();
        }
        if (e.isJsonArray()) {
            StringBuilder b = new StringBuilder("[");
            boolean first = true;
            for (JsonElement item : e.getAsJsonArray()) {
                if (!first) b.append(',');
                first = false;
                b.append(canonical(item));
            }
            return b.append(']').toString();
        }
        return e.toString();
    }
}
