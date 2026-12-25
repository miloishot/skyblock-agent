package io.github.bogdanvelicu.kelpie.agent.memory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlaybookStoreTest {
    @TempDir
    Path temp;

    static Playbook base() {
        return new Playbook(1, "park_oak", "forage trees for wood", "gather_tree_resource", "tree_log:OAK",
                "hypixel", "The Park", "Park", 101L, "profile-marker-1", "tool-lore-fp-1",
                "dense oak grove near spawn", List.of("tree:10,64,0", "tree:12,64,0"), 42, 96, 12, 12.5, 5.0, 180,
                1, List.of("stop on unsafe/contested/hazard", "stop on full inventory"), Map.of("variant", "default", "toolPolicy", "held_axe_only"),
                "2026-12-25T12:00:00Z");
    }

    @Test
    void saveLoadRoundTripAllAndAtomicNoTempFiles() throws Exception {
        PlaybookStore store = new PlaybookStore(temp.resolve("playbooks"));
        Playbook p = base();
        store.save(p);
        assertEquals(p, store.load("park_oak").orElseThrow());
        assertEquals(List.of(p), store.all());
        assertTrue(store.load("absent").isEmpty());
        try (var files = Files.list(store.directory())) {
            assertTrue(files.noneMatch(f -> f.getFileName().toString().endsWith(".tmp")));
        }
        assertTrue(store.delete("park_oak"));
        assertFalse(store.delete("park_oak"));
    }

    @Test
    void fingerprintsMustAllMatchOrReasonsIdentifyInvalidation() {
        Playbook p = base();
        Playbook.Context same = new Playbook.Context("hypixel", "The Park", "Park", 101L, "profile-marker-1", "tool-lore-fp-1");
        assertTrue(p.reusableIn(same));
        assertEquals("", p.invalidationReason(same));
        assertEquals("world_fingerprint_changed", p.invalidationReason(new Playbook.Context("hypixel", "The Park", "Park", 102L, "profile-marker-1", "tool-lore-fp-1")));
        assertEquals("profile_changed", p.invalidationReason(new Playbook.Context("hypixel", "The Park", "Park", 101L, "profile-marker-2", "tool-lore-fp-1")));
        assertEquals("tool_changed", p.invalidationReason(new Playbook.Context("hypixel", "The Park", "Park", 101L, "profile-marker-1", "tool-lore-fp-2")));
        assertEquals("world_location_changed", p.invalidationReason(new Playbook.Context("hypixel", "The Park", "Galatea", 101L, "profile-marker-1", "tool-lore-fp-1")));
        assertFalse(p.reusableIn(null));
        assertEquals("missing_context", p.invalidationReason(null));
    }

    @Test
    void corruptOrUnsupportedStoredPlaybookIsRejected() throws Exception {
        PlaybookStore store = new PlaybookStore(temp.resolve("playbooks"));
        store.save(base());
        Path file = store.directory().resolve("park_oak.json");
        Files.writeString(file, "{not valid json", StandardCharsets.UTF_8);
        assertThrows(IllegalStateException.class, () -> store.load("park_oak"));
        Path unsupported = store.directory().resolve("newer.json");
        Files.writeString(unsupported, Files.readString(file).replace("{not valid json", "{}"), StandardCharsets.UTF_8);
        Files.writeString(unsupported, "{\"schemaVersion\":2,\"id\":\"newer\"}", StandardCharsets.UTF_8);
        assertThrows(IllegalStateException.class, () -> store.load("newer"));
    }

    @Test
    void invalidPlaybookCannotBeSavedAndNoCredentialsAreStored() throws Exception {
        PlaybookStore store = new PlaybookStore(temp.resolve("playbooks"));
        assertThrows(IllegalArgumentException.class, () -> new Playbook(2, "x1", "g", "t", "r", "s", "i", "a", 1, "p", "t", "", List.of(), 0,0,0,0,0,0,1, List.of("stop"), Map.of(), "2026-12-25T12:00:00Z"));
        store.save(base());
        String json = Files.readString(store.directory().resolve("park_oak.json"));
        assertFalse(json.toLowerCase().contains("apikey"));
        assertFalse(json.contains("sk-"));
        assertFalse(json.contains("DEEPSEEK_API_KEY"));
    }
}
