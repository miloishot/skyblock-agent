package io.github.bogdanvelicu.kelpie.agent.progression;

import java.util.List;

/** Planner decision with evidence: outcome, why, unmet requirements, quote/budget and confidence. */
public record AcquisitionPlan(String candidateId, UpgradePlanner.Outcome outcome, String reason, List<Requirement> unmet,
                              double quotedCoins, double allowedNow, double coinShortfall, double score, float confidence,
                              CollectionPlan collectionPlan) {
    public AcquisitionPlan {
        unmet = List.copyOf(unmet);
    }
}
