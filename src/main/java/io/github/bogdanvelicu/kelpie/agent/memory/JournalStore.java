package io.github.bogdanvelicu.kelpie.agent.memory;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Durable append-only journal under a caller-supplied memory directory. File I/O only, no Minecraft types, secrets,
 * player names, or network. Opening recovers a torn/corrupt tail (preserving bad bytes in corrupt/) and migrates legacy
 * v0 lines to checksummed v1. Compaction writes daily journals/snapshots atomically and never deletes events.jsonl.
 */
public final class JournalStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private final Path dir;
    private final Path eventsFile;
    private final Path profileFile;
    private final ZoneId zone;
    private List<EventCodec.Event> events = new ArrayList<>();
    private ProfileState state = new ProfileState();

    private JournalStore(Path dir, ZoneId zone) {
        this.dir = dir;
        this.eventsFile = dir.resolve("events.jsonl");
        this.profileFile = dir.resolve("profile.json");
        this.zone = zone;
    }

    public static JournalStore open(Path memoryDir, ZoneId zone) throws IOException {
        JournalStore store = new JournalStore(memoryDir, zone == null ? ZoneId.of("Asia/Singapore") : zone);
        Files.createDirectories(store.dir);
        store.events = store.recoverAndRead();
        store.loadProfile();
        return store;
    }

    public Path directory() {
        return dir;
    }

    public synchronized EventCodec.Event append(EventCodec.Type type, Instant at, Map<String, Object> data)
            throws IOException {
        long seq = Math.max(state.lastSequence, events.isEmpty() ? 0 : events.get(events.size() - 1).seq()) + 1;
        EventCodec.Event event = EventCodec.create(seq, at == null ? Instant.now() : at, type, data);
        byte[] line = (EventCodec.encodeLine(event) + "\n").getBytes(StandardCharsets.UTF_8);
        try (FileChannel channel = FileChannel.open(eventsFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                StandardOpenOption.APPEND)) {
            channel.write(ByteBuffer.wrap(line));
            channel.force(true);
        }
        events.add(event);
        state.lastSequence = seq;
        state.lastEventAt = event.at().toString();
        return event;
    }

    public synchronized List<EventCodec.Event> replay() {
        return List.copyOf(events);
    }

    /** Last N verified events in chronological order (empty if N <= 0). */
    public synchronized List<EventCodec.Event> last(int n) {
        if (n <= 0) {
            return List.of();
        }
        int from = Math.max(0, events.size() - n);
        return List.copyOf(events.subList(from, events.size()));
    }

    public synchronized ProfileState state() {
        return state;
    }

    /** Compact in-memory events into journals/YYYY-MM-DD.json, profile.json and snapshots/latest.json atomically. */
    public synchronized Compactor.Compaction compact() throws IOException {
        Compactor.Compaction c = Compactor.compact(events, zone);
        Path journalsDir = dir.resolve("journals");
        Files.createDirectories(journalsDir);
        for (Compactor.DailyJournal journal : c.journals().values()) {
            atomicWrite(journalsDir.resolve(journal.date() + ".json"), GSON.toJson(journal) + System.lineSeparator());
            atomicWrite(journalsDir.resolve(journal.date() + ".txt"), journal.humanReadableSummary() + System.lineSeparator());
        }
        atomicWrite(profileFile, GSON.toJson(c.profile()) + System.lineSeparator());
        Map<String, Object> latest = new LinkedHashMap<>();
        latest.put("schemaVersion", 1);
        latest.put("lastSequence", c.profile().lastSequence);
        latest.put("journals", new ArrayList<>(c.journals().keySet()));
        latest.put("profile", c.profile());
        latest.put("spendLedgerRefs", c.profile().spendLedgerRefs);
        atomicWrite(dir.resolve("snapshots").resolve("latest.json"), GSON.toJson(latest) + System.lineSeparator());
        state = c.profile();
        return c;
    }

    private void loadProfile() throws IOException {
        if (Files.exists(profileFile)) {
            try {
                ProfileState loaded = GSON.fromJson(Files.readString(profileFile, StandardCharsets.UTF_8), ProfileState.class);
                if (loaded != null && loaded.schemaVersion == 1) {
                    state = loaded;
                }
            } catch (RuntimeException ignored) {
                // A damaged derived snapshot is rebuilt from the durable events by compact(); do not modify events.jsonl.
                state = new ProfileState();
            }
        }
        if (!events.isEmpty()) {
            EventCodec.Event last = events.get(events.size() - 1);
            if (state.lastSequence < last.seq()) {
                state.lastSequence = last.seq();
                state.lastEventAt = last.at().toString();
            }
        }
    }

    /**
     * Read valid lines from the beginning, migrating legacy v0 or stopping at the first corrupt/partial line. Corrupt
     * tail bytes are saved under corrupt/ before events.jsonl is atomically rewritten to the verified prefix.
     */
    private List<EventCodec.Event> recoverAndRead() throws IOException {
        if (!Files.exists(eventsFile)) {
            return new ArrayList<>();
        }
        String content = Files.readString(eventsFile, StandardCharsets.UTF_8);
        List<EventCodec.Event> good = new ArrayList<>();
        List<String> goodLines = new ArrayList<>();
        boolean migrated = false;
        int pos = 0;
        int corruptStart = -1;
        while (pos < content.length()) {
            int nl = content.indexOf('\n', pos);
            String raw = nl < 0 ? content.substring(pos) : content.substring(pos, nl);
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                pos = nl < 0 ? content.length() : nl + 1;
                continue;
            }
            EventCodec.Event event;
            try {
                event = EventCodec.decodeLine(trimmed);
            } catch (IOException primary) {
                try {
                    event = EventCodec.migrateV0Line(trimmed);
                    migrated = true;
                } catch (IOException legacy) {
                    corruptStart = pos;
                    break;
                }
            }
            good.add(event);
            goodLines.add(EventCodec.encodeLine(event));
            pos = nl < 0 ? content.length() : nl + 1;
        }
        boolean needsRewrite = corruptStart >= 0 || migrated || (content.length() > 0 && !content.endsWith("\n"));
        if (needsRewrite) {
            if (migrated && goodLines.size() > 0) {
                atomicWrite(dir.resolve("events.v0.bak"), content);
            }
            if (corruptStart >= 0) {
                Path corruptDir = dir.resolve("corrupt");
                Files.createDirectories(corruptDir);
                atomicWrite(corruptDir.resolve("events-tail-" + System.nanoTime() + ".bak"),
                        content.substring(corruptStart));
            }
            String prefix = goodLines.isEmpty() ? "" : String.join("\n", goodLines) + "\n";
            atomicWrite(eventsFile, prefix);
        }
        return good;
    }

    private static void atomicWrite(Path file, String text) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temp, text, StandardCharsets.UTF_8);
        try {
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
