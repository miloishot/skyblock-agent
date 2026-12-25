package io.github.bogdanvelicu.kelpie.agent.memory;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure passive account scanner. It converts raw readings into source-attributed Observed values and a conservative
 * profile classification. It never sends chat, opens menus, moves, or hardcodes a wallet/item value.
 */
public final class AccountScanner {
    private static final String SOURCE = "passive-readings";
    private static final float PASSIVE_CONFIDENCE = 0.75f;
    private static final double FRESH_SPAWN_RADIUS = 12.0;
    private static final int EARLY_HUB_MAX_ITEMS = 12;

    private AccountScanner() {
    }

    public static ProfileSnapshot scan(AccountReadings r, Instant observedAt) {
        Instant at = observedAt == null ? Instant.now() : observedAt;
        String ts = at.toString();
        ProfileSnapshot s = new ProfileSnapshot();
        s.observedAt = ts;
        s.source = SOURCE;
        if (r == null) {
            s.server = unknown(ts); s.island = unknown(ts); s.area = unknown(ts); s.subArea = unknown(ts);
            s.coords = unknown(ts); s.purse = unknown(ts); s.coins = unknown(ts); s.hotbar = unknown(ts);
            s.inventory = unknown(ts); s.equipment = unknown(ts); s.pet = unknown(ts); s.health = unknown(ts);
            s.mana = unknown(ts); s.maxMana = unknown(ts); s.effects = unknown(ts); s.sidebar = unknown(ts);
            s.tab = unknown(ts); s.visibleEntities = unknown(ts); s.screen = unknown(ts); s.chat = unknown(ts);
            s.minionIndicators = unknown(ts); s.cooldowns = unknown(ts);
            return s;
        }
        s.server = text(r.server, ts);
        s.island = text(r.island, ts);
        s.area = text(r.area, ts);
        s.subArea = text(r.subArea, ts);
        s.coords = ProfileSnapshot.Observed.of(r.coords, SOURCE, ts, PASSIVE_CONFIDENCE);
        s.purse = finite(r.purse, ts);
        s.coins = finite(r.coins, ts);
        s.hotbar = list(r.hotbar, ts);
        s.inventory = list(r.inventory, ts);
        s.equipment = list(r.equipment, ts);
        s.pet = ProfileSnapshot.Observed.of(r.pet, SOURCE, ts, PASSIVE_CONFIDENCE);
        s.health = r.health == null || !Float.isFinite(r.health) || r.health < 0 ? unknown(ts)
                : ProfileSnapshot.Observed.of(r.health, SOURCE, ts, PASSIVE_CONFIDENCE);
        s.mana = r.mana == null || r.mana < 0 ? unknown(ts) : ProfileSnapshot.Observed.of(r.mana, SOURCE, ts, PASSIVE_CONFIDENCE);
        s.maxMana = r.maxMana == null || r.maxMana <= 0 ? unknown(ts) : ProfileSnapshot.Observed.of(r.maxMana, SOURCE, ts, PASSIVE_CONFIDENCE);
        s.effects = list(r.effects, ts);
        s.sidebar = list(r.sidebar, ts);
        s.tab = list(r.tab, ts);
        s.visibleEntities = list(r.visibleEntities, ts);
        s.screen = ProfileSnapshot.Observed.of(r.screen, SOURCE, ts, PASSIVE_CONFIDENCE);
        s.chat = list(r.chat, ts);
        s.minionIndicators = map(r.minionIndicators, ts);
        s.cooldowns = map(r.cooldowns, ts);
        classify(s, r);
        return s;
    }

    private static void classify(ProfileSnapshot s, AccountReadings r) {
        String area = lower(r.area);
        String island = lower(r.island);
        String place = area + " " + island;
        if (place.contains("garden")) {
            s.classification = "GARDEN_UNLOCKED";
            s.classificationReason = "readable area/island text contains Garden";
            s.classificationConfidence = 0.9;
            return;
        }
        boolean privateIsland = place.contains("private island") || place.contains("your island");
        if (privateIsland && r.coords != null && s.hotbar.known() && s.inventory.known()) {
            double dx = r.coords.x() - 0.5;
            double dz = r.coords.z() - 0.5;
            int items = s.hotbar.value().size() + s.inventory.value().size();
            if (dx * dx + dz * dz <= FRESH_SPAWN_RADIUS * FRESH_SPAWN_RADIUS && items <= 4) {
                s.classification = "FRESH_ISLAND_SPAWN";
                s.classificationReason = "Private Island, near spawn, readable inventory has at most 4 items";
                s.classificationConfidence = 0.7;
                return;
            }
        }
        if (area.contains("hub") && s.health.known() && s.mana.known() && s.purse.known() && s.hotbar.known()
                && s.inventory.known() && !s.pet.known()) {
            int items = s.hotbar.value().size() + s.inventory.value().size();
            if (items <= EARLY_HUB_MAX_ITEMS) {
                s.classification = "EARLY_HUB";
                s.classificationReason = "Hub with readable health/mana/purse, no pet observed and at most 12 readable items; structural heuristic only";
                s.classificationConfidence = 0.45;
                return;
            }
        }
        s.classification = "UNKNOWN";
        s.classificationReason = "not enough readable evidence for a known profile class";
        s.classificationConfidence = 0;
    }

    private static String lower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }

    private static <T> ProfileSnapshot.Observed<T> unknown(String ts) {
        return ProfileSnapshot.Observed.unknown(SOURCE, ts);
    }

    private static ProfileSnapshot.Observed<String> text(String v, String ts) {
        return v == null || v.isBlank() ? unknown(ts) : ProfileSnapshot.Observed.of(v, SOURCE, ts, PASSIVE_CONFIDENCE);
    }

    private static ProfileSnapshot.Observed<Double> finite(Double v, String ts) {
        return v == null || !Double.isFinite(v) || v < 0 ? unknown(ts) : ProfileSnapshot.Observed.of(v, SOURCE, ts, PASSIVE_CONFIDENCE);
    }

    private static <T> ProfileSnapshot.Observed<List<T>> list(List<T> v, String ts) {
        return v == null ? unknown(ts) : ProfileSnapshot.Observed.of(List.copyOf(v), SOURCE, ts, PASSIVE_CONFIDENCE);
    }

    private static <K, V> ProfileSnapshot.Observed<Map<K, V>> map(Map<K, V> v, String ts) {
        return v == null ? unknown(ts) : ProfileSnapshot.Observed.of(Map.copyOf(v), SOURCE, ts, PASSIVE_CONFIDENCE);
    }
}
