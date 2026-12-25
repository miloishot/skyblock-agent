package io.github.bogdanvelicu.kelpie.agent.memory;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Atomic local playbook storage; only validated schema v1 records load. Corrupt/stale-version files are rejected. */
public final class PlaybookStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private final Path dir;

    public PlaybookStore(Path dir) {
        if (dir == null) throw new IllegalArgumentException("dir required");
        this.dir = dir;
    }

    public Path directory() { return dir; }

    public synchronized void save(Playbook playbook) throws IOException {
        if (playbook == null) throw new IllegalArgumentException("playbook required");
        Files.createDirectories(dir);
        atomicWrite(file(playbook.id()), GSON.toJson(playbook) + System.lineSeparator());
    }

    /** Empty when absent; throws IllegalStateException for corrupt/invalid/unsupported stored data. */
    public synchronized Optional<Playbook> load(String id) throws IOException {
        if (id == null || !id.matches("[a-z][a-z0-9_-]{1,63}")) throw new IllegalArgumentException("invalid playbook id");
        Path f = file(id);
        if (!Files.exists(f)) return Optional.empty();
        try {
            Playbook p = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Playbook.class);
            if (p == null) throw new IllegalStateException("corrupt playbook: empty");
            if (p.schemaVersion() != 1) throw new IllegalStateException("unsupported playbook schema " + p.schemaVersion());
            if (!p.id().equals(id)) throw new IllegalStateException("playbook id does not match file");
            return Optional.of(p);
        } catch (RuntimeException e) {
            if (e instanceof IllegalStateException) throw e;
            throw new IllegalStateException("corrupt playbook " + id + ": " + e.getMessage(), e);
        }
    }

    public synchronized List<Playbook> all() throws IOException {
        if (!Files.exists(dir)) return List.of();
        List<Playbook> out = new ArrayList<>();
        try (var stream = Files.list(dir)) {
            for (Path f : stream.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList()) {
                String name = f.getFileName().toString();
                out.add(load(name.substring(0, name.length() - 5)).orElseThrow());
            }
        }
        out.sort(Comparator.comparing(Playbook::id));
        return List.copyOf(out);
    }

    public synchronized boolean delete(String id) throws IOException {
        if (id == null || !id.matches("[a-z][a-z0-9_-]{1,63}")) throw new IllegalArgumentException("invalid playbook id");
        return Files.deleteIfExists(file(id));
    }

    private Path file(String id) { return dir.resolve(id + ".json"); }

    private static void atomicWrite(Path file, String text) throws IOException {
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temp, text, StandardCharsets.UTF_8);
        try {
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
