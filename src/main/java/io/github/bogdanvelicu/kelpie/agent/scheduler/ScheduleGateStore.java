package io.github.bogdanvelicu.kelpie.agent.scheduler;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.YearMonth;

/** Small atomic local JSON store for schedule gate counters; missing/corrupt data restores disabled counters. */
public final class ScheduleGateStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting()
            .registerTypeAdapter(LocalDate.class, (com.google.gson.JsonSerializer<LocalDate>) (s, t, c) -> new JsonPrimitive(s.toString()))
            .registerTypeAdapter(LocalDate.class, (com.google.gson.JsonDeserializer<LocalDate>) (j, t, c) -> LocalDate.parse(j.getAsString()))
            .registerTypeAdapter(YearMonth.class, (com.google.gson.JsonSerializer<YearMonth>) (s, t, c) -> new JsonPrimitive(s.toString()))
            .registerTypeAdapter(YearMonth.class, (com.google.gson.JsonDeserializer<YearMonth>) (j, t, c) -> YearMonth.parse(j.getAsString()))
            .create();
    private final Path file;
    public ScheduleGateStore(Path file) { this.file = file; }
    public ScheduleGateController load() {
        try {
            if (file == null || !Files.isRegularFile(file)) return new ScheduleGateController();
            ScheduleGateController.Snapshot s = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), ScheduleGateController.Snapshot.class);
            return ScheduleGateController.restoreDisabled(s);
        } catch (RuntimeException | IOException e) {
            return new ScheduleGateController();
        }
    }
    public boolean save(ScheduleGateController c) {
        if (file == null || c == null) return false;
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
            Path tmp = file.resolveSibling(file.getFileName().toString() + ".tmp");
            Files.writeString(tmp, GSON.toJson(c.snapshot()), StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            try { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING); }
            return true;
        } catch (RuntimeException | IOException e) { return false; }
    }
}
