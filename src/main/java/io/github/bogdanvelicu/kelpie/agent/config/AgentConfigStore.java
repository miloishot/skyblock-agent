package io.github.bogdanvelicu.kelpie.agent.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Objects;

/**
 * Loads/saves {@link AgentConfig} as JSON next to the game's other agent state. Pure filesystem code: callers pass
 * the path, so tests use a temporary directory and never touch a real game profile.
 *
 * <p>Missing file => defaults written. Invalid JSON or invalid values => defaults returned with a warning; the bad
 * file is left alone for inspection rather than silently overwritten.
 */
public final class AgentConfigStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path file;

    public AgentConfigStore(Path file) {
        this.file = Objects.requireNonNull(file, "file");
    }

    public Path file() {
        return file;
    }

    public record LoadResult(AgentConfig config, String warning, boolean created) {
        public boolean ok() {
            return warning == null;
        }
    }

    public LoadResult loadOrCreate() {
        if (!Files.exists(file)) {
            AgentConfig defaults = AgentConfig.defaults();
            try {
                save(defaults);
                return new LoadResult(defaults, null, true);
            } catch (IOException | RuntimeException e) {
                return new LoadResult(defaults, "Could not write default config: " + e.getMessage(), true);
            }
        }
        try {
            String json = Files.readString(file, StandardCharsets.UTF_8);
            AgentConfig parsed = GSON.fromJson(json, AgentConfig.class);
            if (parsed == null) {
                return new LoadResult(AgentConfig.defaults(), "Config was empty/null; using safe defaults", false);
            }
            List<String> errors = parsed.validate();
            if (!errors.isEmpty()) {
                return new LoadResult(AgentConfig.defaults(), "Invalid config: " + String.join("; ", errors), false);
            }
            return new LoadResult(parsed, null, false);
        } catch (IOException | RuntimeException e) {
            return new LoadResult(AgentConfig.defaults(), "Could not read config: " + e.getMessage(), false);
        }
    }

    public void save(AgentConfig config) throws IOException {
        List<String> errors = config.validate();
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException("Invalid config: " + String.join("; ", errors));
        }
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temporary, GSON.toJson(config) + System.lineSeparator(), StandardCharsets.UTF_8);
        try {
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
