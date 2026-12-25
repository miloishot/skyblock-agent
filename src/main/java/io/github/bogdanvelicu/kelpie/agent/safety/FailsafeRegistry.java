package io.github.bogdanvelicu.kelpie.agent.safety;

/** Pure aggregation of local detector order: hard checks → world change → private/Garden close watcher. */
public final class FailsafeRegistry {
    private final PlayerObservationDetector players = new PlayerObservationDetector();
    private final WorldChangeDetector worlds = new WorldChangeDetector();
    private CheckDetector.Finding evaluate(CheckDetector.Signals s, PlayerObservationDetector.Observation o,
                                           WorldChangeDetector.WorldFingerprint previous, WorldChangeDetector.WorldFingerprint current) {
        CheckDetector.Finding hard = CheckDetector.detect(s);
        if (hard.stop()) return hard;
        CheckDetector.Finding world = worlds.detect(previous, current);
        if (world.stop()) return world;
        return players.detect(o);
    }
    public CheckDetector.Finding check(CheckDetector.Signals s, PlayerObservationDetector.Observation o,
                                       WorldChangeDetector.WorldFingerprint previous, WorldChangeDetector.WorldFingerprint current) {
        return evaluate(s, o, previous, current);
    }
}
