package io.github.bogdanvelicu.kelpie.agent.progression;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Observed/fixture progress inputs and market quotes. Missing entries are unknown, never guessed. */
public record ProgressState(double purse, Map<String, Double> items, Map<String, Integer> collectionTiers,
                            Map<String, Integer> skillLevels, Set<String> unlocked, Set<String> locations,
                            Map<String, PriceQuote> prices, Set<String> vetoed, double deployedTodayUsd) {
    public record PriceQuote(double coins, long observedAtMs, String source) {
        public PriceQuote {
            if (!Double.isFinite(coins) || coins < 0) throw new IllegalArgumentException("price must be finite/non-negative");
            if (observedAtMs <= 0) throw new IllegalArgumentException("observedAtMs must be positive");
            if (source == null || source.isBlank()) throw new IllegalArgumentException("price source required");
        }
    }

    public ProgressState {
        if (!Double.isFinite(purse) || purse < 0) throw new IllegalArgumentException("purse must be finite/non-negative");
        if (!Double.isFinite(deployedTodayUsd) || deployedTodayUsd < 0) throw new IllegalArgumentException("deployedTodayUsd invalid");
        items = copy(items); collectionTiers = copy(collectionTiers); skillLevels = copy(skillLevels);
        unlocked = unlocked == null ? Set.of() : Set.copyOf(unlocked);
        locations = locations == null ? Set.of() : Set.copyOf(locations);
        prices = copy(prices);
        vetoed = vetoed == null ? Set.of() : Set.copyOf(vetoed);
        for (Double v : items.values()) if (v == null || !Double.isFinite(v) || v < 0) throw new IllegalArgumentException("item quantity invalid");
        for (Integer v : collectionTiers.values()) if (v == null || v < 0) throw new IllegalArgumentException("collection tier invalid");
        for (Integer v : skillLevels.values()) if (v == null || v < 0) throw new IllegalArgumentException("skill level invalid");
    }

    private static <K, V> Map<K, V> copy(Map<K, V> m) {
        return m == null ? Map.of() : java.util.Collections.unmodifiableMap(new LinkedHashMap<>(m));
    }
}
