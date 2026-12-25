package io.github.bogdanvelicu.kelpie.agent.movement;

import io.github.bogdanvelicu.kelpie.util.path.TeleportItem;
import io.github.bogdanvelicu.kelpie.util.path.TravelAbility;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CapabilityBridgeTest {
    private static final CapabilityRegistry REG = CapabilityRegistry.loadBundled();
    private static final TeleportItem AOTE = new TeleportItem(0, 8, 50, 0, 0);
    private static final TeleportItem AOTV = new TeleportItem(1, 8, 50, 12, 40);

    private static ResourceModel.Observation obs(float mana, float soulflow, Set<String> traits, TeleportItem item) {
        return new ResourceModel.Observation(20f, 20f, mana, 200f, soulflow, 20f, Map.of(), traits, item);
    }

    @Test
    void bundledRegistryLoadsOfflineWithSafeDefaultsAndKnownImplementationSources() {
        assertTrue(REG.size() >= 10);
        CapabilityRegistry.Capability walk = REG.find("base_walk").orElseThrow();
        assertTrue(walk.defaultEnabled());
        assertTrue(walk.worksIn("hub"));
        CapabilityRegistry.Capability aote = REG.find("aote_instant").orElseThrow();
        assertTrue(aote.defaultEnabled());
        assertTrue(aote.hasTravelImplementation());
        assertTrue(aote.source().contains("TravelAbility.InstantTransmission"));
        CapabilityRegistry.Capability ether = REG.find("aotv_etherwarp").orElseThrow();
        assertFalse(ether.defaultEnabled(), "high-risk Etherwarp must start disabled");
        assertTrue(ether.isHighRisk());
        for (String id : List.of("rogue_speed", "spring_boots", "tarantula_boots", "grappling_hook", "ender_pearl",
                "treecapitator_sweep", "throwing_axe_sweep", "warp_scroll")) {
            assertFalse(REG.find(id).orElseThrow().defaultEnabled(), id + " must start disabled");
        }
        for (CapabilityRegistry.Capability c : REG.all()) {
            if (c.isHighRisk()) {
                assertFalse(c.defaultEnabled(), c.id());
            }
            assertFalse(c.source().isBlank());
            assertFalse(c.notes().isBlank());
        }
        assertTrue(REG.find("throwing_axe_sweep").orElseThrow().notes().contains("Park Enthusiast"));
    }

    @Test
    void malformedSchemasAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> CapabilityRegistry.parse("{bad json"));
        assertThrows(IllegalArgumentException.class, () -> CapabilityRegistry.parse("{\"schemaVersion\":2,\"capabilities\":[]}"));
        assertThrows(IllegalArgumentException.class, () -> CapabilityRegistry.parse(
                "{\"schemaVersion\":1,\"capabilities\":[{\"id\":\"x_bad\",\"name\":\"x\",\"category\":\"ITEM_ABILITY\","
                        + "\"risk\":\"HIGH\",\"defaultEnabled\":true,\"worldScopes\":[\"skyblock\"],"
                        + "\"cost\":{\"mana\":0,\"soulflow\":0,\"cooldownTicks\":0,\"minHealthFraction\":0},"
                        + "\"handler\":\"none\",\"source\":\"test\",\"notes\":\"\"}]}"));
    }

    @Test
    void unknownCapabilityAndDisabledNewAbilitiesAreRejected() {
        CapabilityBridge bridge = new CapabilityBridge(REG, Map.of());
        assertEquals("unknown_capability", bridge.check("definitely_not_real", obs(200, 20, Set.of(), null), "skyblock").reason());
        assertEquals("capability_disabled", bridge.check("grappling_hook",
                obs(200, 20, Set.of("grappling_hook"), null), "skyblock").reason());
        assertEquals("capability_disabled", bridge.check("aotv_etherwarp",
                obs(200, 20, Set.of(), AOTV), "skyblock").reason());
    }

    @Test
    void missingOrWrongItemIsUnavailableAndNeverGuessedFromLore() {
        CapabilityBridge bridge = new CapabilityBridge(REG, Map.of("grappling_hook", true, "aotv_etherwarp", true));
        assertEquals("missing_travel_item", bridge.check("aote_instant", obs(200, 20, Set.of(), null), "skyblock").reason());
        assertEquals("missing_travel_item", bridge.check("aotv_etherwarp", obs(200, 20, Set.of(), AOTE), "skyblock").reason(),
                "AOTE without Etherwarp lore must not enable Etherwarp");
        assertEquals("missing_item", bridge.check("grappling_hook", obs(200, 20, Set.of(), null), "skyblock").reason());
        assertEquals("missing_item", bridge.check("grappling_hook",
                obs(200, 20, Set.of("wrong_item"), null), "skyblock").reason());
        assertTrue(bridge.check("grappling_hook", obs(200, 20, Set.of("grappling_hook"), null), "skyblock").available());
    }

    @Test
    void liveResourcesWorldScopeAndCooldownsGateTheBridge() {
        CapabilityBridge bridge = new CapabilityBridge(REG, Map.of("aotv_etherwarp", true));
        assertEquals("low_mana", bridge.check("aote_instant", obs(10, 20, Set.of(), AOTE), "skyblock").reason());
        assertEquals("low_health", bridge.check("aote_instant",
                new ResourceModel.Observation(1f, 20f, 200f, 200f, 20f, 20f, Map.of(), Set.of(), AOTE), "skyblock").reason());
        assertEquals("wrong_world_scope", bridge.check("aote_instant", obs(200, 20, Set.of(), AOTE), "lobby").reason());
        assertEquals("cooldown", bridge.check("aote_instant",
                new ResourceModel.Observation(20f, 20f, 200f, 200f, 20f, 20f, Map.of("aote_instant", 3), Set.of(), AOTE),
                "skyblock").reason());
        assertEquals("low_soulflow", bridge.check("aotv_etherwarp", obs(200, 1, Set.of(), AOTV), "skyblock").reason());
        assertTrue(bridge.check("aotv_etherwarp", obs(200, 2, Set.of(), AOTV), "skyblock").available());
    }

    @Test
    void allowedTravelAbilitiesAreExactExistingKelpieImplementations() {
        CapabilityBridge off = new CapabilityBridge(REG, Map.of());
        List<TravelAbility> aoteOnly = off.allowedTravelAbilities(obs(200, 20, Set.of(), AOTE), "skyblock");
        assertEquals(1, aoteOnly.size());
        assertInstanceOf(TravelAbility.InstantTransmission.class, aoteOnly.get(0));
        assertEquals(8.0, aoteOnly.get(0).range());

        List<TravelAbility> defaultAotv = off.allowedTravelAbilities(obs(200, 20, Set.of(), AOTV), "skyblock");
        assertEquals(1, defaultAotv.size(), "Etherwarp is high-risk/off by default; instant remains permitted");
        assertInstanceOf(TravelAbility.InstantTransmission.class, defaultAotv.get(0));

        CapabilityBridge on = new CapabilityBridge(REG, Map.of("aotv_etherwarp", true));
        List<TravelAbility> enabled = on.allowedTravelAbilities(obs(200, 20, Set.of(), AOTV), "skyblock");
        assertEquals(2, enabled.size());
        assertInstanceOf(TravelAbility.Etherwarp.class, enabled.get(0));
        assertInstanceOf(TravelAbility.InstantTransmission.class, enabled.get(1));
        assertEquals(12.0, enabled.get(0).range());
        assertTrue(enabled.get(0).sneak());
        assertFalse(enabled.get(1).sneak());

        assertTrue(on.allowedTravelAbilities(obs(200, 20, Set.of(), null), "skyblock").isEmpty());
        assertTrue(on.allowedTravelAbilities(obs(200, 20, Set.of(), AOTV), "lobby").isEmpty());
        assertTrue(on.allowedTravelAbilities(obs(5, 20, Set.of(), AOTV), "skyblock").isEmpty(), "insufficient mana removes options");
    }

    @Test
    void observationValidationRejectsImpossibleSnapshots() {
        assertThrows(IllegalArgumentException.class, () -> new ResourceModel.Observation(-1, 20, 0, 200, 0, 20,
                Map.of(), Set.of(), null));
        assertThrows(IllegalArgumentException.class, () -> new ResourceModel.Observation(25, 20, 0, 200, 0, 20,
                Map.of(), Set.of(), null));
        assertThrows(IllegalArgumentException.class, () -> new ResourceModel.Observation(20, 20, 0, 200, 0, 20,
                Map.of("aote_instant", -1), Set.of(), null));
    }
}
