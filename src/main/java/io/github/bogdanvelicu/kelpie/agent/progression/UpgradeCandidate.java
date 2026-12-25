package io.github.bogdanvelicu.kelpie.agent.progression;

import java.util.List;

/**
 * Upgrade proposal fixture/catalogue entry. {@code benefit} and {@code priority} are relative utility weights, not
 * currency; the actual purchase cost always comes from an observed {@link ProgressState.PriceQuote}.
 */
public record UpgradeCandidate(String id, String name, double benefit, double priority, List<Requirement> requirements,
                               String steppingStoneFor) {
    public UpgradeCandidate {
        if (id == null || id.isBlank() || name == null || name.isBlank()) throw new IllegalArgumentException("id/name required");
        if (!Double.isFinite(benefit) || benefit <= 0 || !Double.isFinite(priority) || priority <= 0) {
            throw new IllegalArgumentException("benefit/priority must be positive finite");
        }
        requirements = requirements == null ? List.of() : List.copyOf(requirements);
        steppingStoneFor = steppingStoneFor == null ? "" : steppingStoneFor;
    }

    public boolean isSteppingStone() {
        return !steppingStoneFor.isBlank();
    }
}
