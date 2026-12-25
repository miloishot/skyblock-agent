package io.github.bogdanvelicu.kelpie.agent.progression;

import java.util.ArrayList;
import java.util.List;

/** Partitions unmet requirements by kind so the planner can explain the next useful action. */
public final class GapAnalyzer {
    private GapAnalyzer() {
    }

    public record Gaps(List<Requirement> unmet, List<Requirement> collection, List<Requirement> skill,
                       List<Requirement> material, List<Requirement> unlock, List<Requirement> location,
                       List<Requirement> unknown) {
        public boolean hasUnknown() { return !unknown.isEmpty(); }
        public boolean hasHardBlock() { return !unlock.isEmpty() || !location.isEmpty(); }
    }

    public static Gaps analyze(ProgressState state, UpgradeCandidate candidate) {
        List<Requirement> unmet = new ArrayList<>(), collection = new ArrayList<>(), skill = new ArrayList<>(),
                material = new ArrayList<>(), unlock = new ArrayList<>(), location = new ArrayList<>(), unknown = new ArrayList<>();
        for (Requirement r : candidate.requirements()) {
            if (r.satisfied(state)) continue;
            unmet.add(r);
            switch (r.kind()) {
                case COLLECTION -> collection.add(r);
                case SKILL -> skill.add(r);
                case MATERIAL -> material.add(r);
                case UNLOCK -> unlock.add(r);
                case LOCATION -> location.add(r);
                case UNKNOWN -> unknown.add(r);
            }
        }
        return new Gaps(List.copyOf(unmet), List.copyOf(collection), List.copyOf(skill), List.copyOf(material),
                List.copyOf(unlock), List.copyOf(location), List.copyOf(unknown));
    }
}
