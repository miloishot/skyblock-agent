package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

/** Local-only robustness smoke test against genuine Litematica files already on this machine; skipped elsewhere. */
class LitematicaRealFileSmokeTest {
    @Test void readsGenuineLocalLitematicaSchematics() throws Exception {
        Path dir = Path.of("C:/Users/USER/AppData/Roaming/.minecraft/schematics");
        Assumptions.assumeTrue(Files.isDirectory(dir), "local real schematic directory absent");
        int loaded = 0;
        try (var files = Files.list(dir)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".litematic")).limit(4).toList()) {
                var r = LitematicaLoader.load(f);
                assertTrue(r.ok(), f.getFileName() + " failed: " + r.reason());
                var s = r.schematic();
                assertTrue(s.width() > 0 && s.height() > 0 && s.length() > 0);
                assertFalse(s.blocks().isEmpty(), f.getFileName() + " loaded no non-air blocks");
                System.out.println("[litematica-real-smoke] " + f.getFileName() + " " + s.width() + "x" + s.height() + "x" + s.length()
                        + " nonair=" + s.blocks().size());
                loaded++;
            }
        }
        assertTrue(loaded > 0, "expected at least one genuine local .litematic");
    }
}
