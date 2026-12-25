package io.github.bogdanvelicu.kelpie.agent.safety;

/**
 * Close/following-player suspicion only in Private Island/Garden. Ordinary Hub bystanders or private-area passers-by
 * without sustained close watching/following do not stop automation.
 */
public final class PlayerObservationDetector {
    public record Observation(boolean privateIslandOrGarden, boolean hub, int otherPlayersVisible, double nearestDistanceBlocks,
                              boolean following, int ticksFollowing, boolean closelyWatching, int ticksClose) {
        public Observation {
            if (otherPlayersVisible < 0 || ticksFollowing < 0 || ticksClose < 0 || !Double.isFinite(nearestDistanceBlocks) || nearestDistanceBlocks < 0)
                throw new IllegalArgumentException("observation values invalid");
        }
    }
    public CheckDetector.Finding detect(Observation o) {
        if (o == null) return CheckDetector.Finding.safe();
        if (!o.privateIslandOrGarden() || o.hub()) return CheckDetector.Finding.safe();
        if (o.otherPlayersVisible() <= 0) return CheckDetector.Finding.safe();
        boolean sustainedFollow = o.following() && o.nearestDistanceBlocks() <= 8.0 && o.ticksFollowing() >= 10;
        boolean sustainedWatch = o.closelyWatching() && o.nearestDistanceBlocks() <= 8.0 && o.ticksClose() >= 20;
        if (sustainedFollow || sustainedWatch)
            return CheckDetector.Finding.stop("CLOSE_WATCHER_PRIVATE_AREA", "sustained close/following player in Private Island/Garden");
        return CheckDetector.Finding.safe();
    }
}
