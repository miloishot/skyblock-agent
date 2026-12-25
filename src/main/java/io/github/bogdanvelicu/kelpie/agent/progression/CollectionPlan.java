package io.github.bogdanvelicu.kelpie.agent.progression;

/** Specific collection-tier farming needed before an upgrade can be bought. */
public record CollectionPlan(String candidateId, String collection, int currentTier, int requiredTier, int deficit) {
    public static CollectionPlan from(String candidateId, ProgressState state, Requirement unmet) {
        int current = state.collectionTiers().getOrDefault(unmet.target(), 0);
        int required = (int) Math.ceil(unmet.required());
        return new CollectionPlan(candidateId, unmet.target(), current, required, Math.max(0, required - current));
    }
}
