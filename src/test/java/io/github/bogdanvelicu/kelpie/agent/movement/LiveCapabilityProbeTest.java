package io.github.bogdanvelicu.kelpie.agent.movement;

import io.github.bogdanvelicu.kelpie.util.path.TeleportItem;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LiveCapabilityProbeTest {
    private record FakeSource(String worldScope, TeleportItem item, float health, float maxHealth, int mana, int maxMana,
                              int soulflow, int maxSoulflow) implements LiveCapabilityProbe.Source {
        @Override
        public TeleportItem teleportItem() {
            return item;
        }

        @Override
        public Map<String, Integer> cooldowns() {
            return Map.of();
        }

        @Override
        public Set<String> itemTraits() {
            return Set.of();
        }
    }

    private static final CapabilityRegistry REG = CapabilityRegistry.loadBundled();

    @Test
    void liveReadingsBuildObservationThatPassesBridgeOnlyInAllowedSkyblockScope() {
        LiveCapabilityProbe.Source src = new FakeSource("Hub", new TeleportItem(2, 8, 45, 0, 0), 18f, 20f, 150, 200,
                -1, -1);
        ResourceModel.Observation obs = LiveCapabilityProbe.observe(src);
        assertEquals(18f, obs.health());
        assertEquals(150f, obs.mana());
        assertEquals(0f, obs.soulflow(), "unknown Soulflow is zero, never assumed");
        assertEquals(8, obs.teleportItem().instantRange());
        String scope = LiveCapabilityProbe.safeScope(src, true, true);
        assertEquals("skyblock", scope);
        CapabilityBridge bridge = new CapabilityBridge(REG, Map.of());
        assertTrue(bridge.check("aote_instant", obs, scope).available());
        assertEquals("outside_skyblock", LiveCapabilityProbe.safeScope(src, false, true));
        assertFalse(bridge.check("aote_instant", obs, LiveCapabilityProbe.safeScope(src, true, false)).available());
        assertFalse(bridge.check("aote_instant", obs, "outside_skyblock").available());
    }

    @Test
    void unknownManaOrHealthNeverMakesACostlyAbilityLookAvailable() {
        LiveCapabilityProbe.Source unknownMana = new FakeSource("Hub", new TeleportItem(2, 8, 45, 0, 0), 20f, 20f,
                -1, -1, -1, -1);
        ResourceModel.Observation obs = LiveCapabilityProbe.observe(unknownMana);
        assertEquals(0f, obs.mana());
        assertEquals(0f, obs.maxMana());
        CapabilityBridge bridge = new CapabilityBridge(REG, Map.of());
        assertEquals("low_mana", bridge.check("aote_instant", obs, "skyblock").reason());
        assertTrue(bridge.check("base_walk", obs, "skyblock").available(), "no-cost baseline remains usable");

        LiveCapabilityProbe.Source unknownHealth = new FakeSource("Hub", null, 20f, -1f, 100, 200, 0, 0);
        assertNull(LiveCapabilityProbe.observe(unknownHealth), "unusable health must not produce an observation");
        assertNull(LiveCapabilityProbe.observe(null));
    }

    @Test
    void missingOrWrongItemAndBlockedZoneStayUnavailable() {
        CapabilityBridge bridge = new CapabilityBridge(REG, Map.of());
        ResourceModel.Observation noItem = LiveCapabilityProbe.observe(new FakeSource("Hub", null, 20f, 20f, 200, 200,
                0, 0));
        assertEquals("missing_travel_item", bridge.check("aote_instant", noItem, "skyblock").reason());
        ResourceModel.Observation emptyLore = LiveCapabilityProbe.observe(new FakeSource("", null, 20f, 20f, 200, 200,
                0, 0));
        assertEquals("wrong_world_scope", bridge.check("aote_instant", emptyLore,
                LiveCapabilityProbe.safeScope(new FakeSource("", null, 20f, 20f, 200, 200, 0, 0), true, true)).reason());
    }
}
