package io.github.bogdanvelicu.kelpie.agent.safety;

/** Detects any world/location/fingerprint/dimension change after first baseline; first observation is safe baseline. */
public final class WorldChangeDetector {
    public record WorldFingerprint(String server, String dimension, String island, String area, long worldFingerprint) {
        public WorldFingerprint {
            server = server == null ? "" : server; dimension = dimension == null ? "" : dimension;
            island = island == null ? "" : island; area = area == null ? "" : area;
        }
    }
    public CheckDetector.Finding detect(WorldFingerprint previous, WorldFingerprint current) {
        if (current == null) return CheckDetector.Finding.stop("WORLD_UNKNOWN", "world fingerprint missing; fail closed");
        if (previous == null) return CheckDetector.Finding.safe();
        if (!previous.equals(current)) {
            return CheckDetector.Finding.stop("WORLD_CHANGED", "world/location changed: " + previous + " -> " + current);
        }
        return CheckDetector.Finding.safe();
    }
}
