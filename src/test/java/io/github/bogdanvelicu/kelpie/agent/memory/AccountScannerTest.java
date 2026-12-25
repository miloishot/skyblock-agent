package io.github.bogdanvelicu.kelpie.agent.memory;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccountScannerTest {
    private static final Instant AT = Instant.parse("2026-12-25T13:00:00Z");

    private static AccountReadings readableReadings() {
        AccountReadings r = new AccountReadings();
        r.server = "hypixel";
        r.area = "Your Island";
        r.island = "Private Island";
        r.coords = new ProfileSnapshot.Coordinates(2, -60, 3);
        r.health = 20f;
        r.mana = 120;
        r.maxMana = 120;
        r.purse = 0.0;
        r.hotbar = List.of();
        r.inventory = List.of(new ProfileSnapshot.ItemInfo(9, "Wheat", List.of("x1")));
        return r;
    }

    @Test
    void nullOrUnreadableReadingsBecomeUnknownNotDefaultValues() {
        ProfileSnapshot s = AccountScanner.scan(null, AT);
        assertFalse(s.server.known());
        assertFalse(s.coords.known());
        assertFalse(s.mana.known());
        assertFalse(s.inventory.known());
        assertEquals(0f, s.mana.confidence());
        assertEquals("UNKNOWN", s.classification);
        assertEquals(0, s.classificationConfidence);
        assertEquals("passive-readings", s.mana.source());
        assertEquals(AT.toString(), s.observedAt);
        AccountReadings empty = new AccountReadings();
        empty.health = -1f;
        empty.mana = -1;
        empty.purse = Double.NaN;
        ProfileSnapshot e = AccountScanner.scan(empty, AT);
        assertFalse(e.health.known());
        assertFalse(e.mana.known());
        assertFalse(e.purse.known());
        assertEquals("UNKNOWN", e.classification);
    }

    @Test
    void freshPrivateIslandSpawnIsClassifiedFromObservedStructureAndUnknownsRemainUnknown() {
        AccountReadings r = readableReadings();
        ProfileSnapshot s = AccountScanner.scan(r, AT);
        assertEquals("FRESH_ISLAND_SPAWN", s.classification);
        assertEquals(0.7, s.classificationConfidence, 0.0001);
        assertTrue(s.hotbar.known());
        assertTrue(s.hotbar.value().isEmpty(), "readable empty hotbar is known empty");
        assertFalse(s.equipment.known(), "unavailable equipment stays UNKNOWN, not an empty list");
        assertFalse(s.screen.known());
        assertFalse(s.minionIndicators.known());
        assertTrue(s.inventory.known());
        String json = new Gson().toJson(s);
        assertTrue(json.contains("\"classification\":\"FRESH_ISLAND_SPAWN\""));
        assertTrue(json.contains("\"confidence\":0.0"));
        assertTrue(json.contains("\"area\":{\"value\":\"Your Island\""));
    }

    @Test
    void earlyHubRequiresReadableEvidenceAndIsOnlyALowConfidenceHeuristic() {
        AccountReadings r = readableReadings();
        r.area = "Hub";
        r.island = "Hub";
        r.purse = 42.5;
        ProfileSnapshot s = AccountScanner.scan(r, AT);
        assertEquals("EARLY_HUB", s.classification);
        assertEquals(0.45, s.classificationConfidence, 0.0001);
        assertTrue(s.classificationReason.contains("structural heuristic"));
        r.purse = null;
        assertEquals("UNKNOWN", AccountScanner.scan(r, AT).classification, "missing purse must not be guessed");
        r.purse = 42.5;
        r.pet = new ProfileSnapshot.ItemInfo(0, "Pet", List.of());
        assertEquals("UNKNOWN", AccountScanner.scan(r, AT).classification, "an observed pet is not an early profile");
    }

    @Test
    void gardenIsDetectedFromReadableAreaAndObservedValidationIsStrict() {
        AccountReadings r = new AccountReadings();
        r.area = "Garden";
        ProfileSnapshot s = AccountScanner.scan(r, AT);
        assertEquals("GARDEN_UNLOCKED", s.classification);
        assertEquals(0.9, s.classificationConfidence, 0.0001);
        assertFalse(s.coords.known());
        assertFalse(s.inventory.known());
        assertThrows(IllegalArgumentException.class,
                () -> new ProfileSnapshot.Observed<>(null, "src", AT.toString(), 0.5f));
        assertThrows(IllegalArgumentException.class,
                () -> new ProfileSnapshot.Observed<>("v", "src", AT.toString(), 1.1f));
        assertTrue(ProfileSnapshot.Observed.of("v", "src", AT.toString(), 0.2f).known());
        assertFalse(ProfileSnapshot.Observed.of(null, "src", AT.toString(), 0.2f).known());
        assertTrue(new ProfileSnapshot.ItemInfo(0, "x", null).lore().isEmpty());
    }
}
