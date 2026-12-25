package io.github.bogdanvelicu.kelpie.agent.movement;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Offline, validated catalogue of movement/travel/item capabilities. Capability records are descriptive; actual
 * teleport planning/flight stays in Kelpie's existing {@code TravelPlanner}, {@code FlightPilot}, {@code Transmission}
 * and {@code TravelAbility} implementations. Unknown item lore never creates a capability.
 */
public final class CapabilityRegistry {
    public static final String RESOURCE = "/assets/skyagent/movement_capabilities.json";
    private static final Set<String> CATEGORIES = Set.of("BASE_LOCOMOTION", "TRAVEL_ABILITY", "ITEM_ABILITY",
            "CONSUMABLE", "TOOL_SWEEP");
    private static final Set<String> RISKS = Set.of("LOW", "MEDIUM", "HIGH");

    /** Resource requirements for a generic (non lore-parsed teleport) capability. */
    public record Cost(float mana, float soulflow, int cooldownTicks, float minHealthFraction) {
        public Cost {
            if (!Float.isFinite(mana) || mana < 0 || !Float.isFinite(soulflow) || soulflow < 0) {
                throw new IllegalArgumentException("resource cost must be finite and non-negative");
            }
            if (cooldownTicks < 0) {
                throw new IllegalArgumentException("cooldownTicks must be non-negative");
            }
            if (!Float.isFinite(minHealthFraction) || minHealthFraction < 0 || minHealthFraction > 1) {
                throw new IllegalArgumentException("minHealthFraction must be in [0,1]");
            }
        }
    }

    public record Capability(String id, String name, String category, String risk, boolean defaultEnabled,
                             List<String> requiredTraits, String travelAbility, List<String> worldScopes, Cost cost,
                             String handler, String source, String notes) {
        public Capability {
            requiredTraits = List.copyOf(requiredTraits);
            worldScopes = List.copyOf(worldScopes);
        }

        public boolean isHighRisk() {
            return risk.equals("HIGH");
        }

        public boolean worksIn(String scope) {
            return worldScopes.contains("any") || worldScopes.contains(scope);
        }

        public boolean hasTravelImplementation() {
            return travelAbility.equals("instant") || travelAbility.equals("etherwarp");
        }
    }

    private final List<Capability> all;
    private final Map<String, Capability> byId;

    private CapabilityRegistry(List<Capability> all) {
        this.all = List.copyOf(all);
        Map<String, Capability> index = new LinkedHashMap<>();
        for (Capability c : all) {
            index.put(c.id(), c);
        }
        this.byId = Collections.unmodifiableMap(index);
    }

    /** Load and validate the bundled offline schema. */
    public static CapabilityRegistry loadBundled() {
        try (InputStream in = CapabilityRegistry.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing bundled capability schema " + RESOURCE);
            }
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("Could not read bundled capability schema", e);
        }
    }

    public static CapabilityRegistry parse(String json) {
        Raw raw;
        try {
            raw = new Gson().fromJson(json, Raw.class);
        } catch (JsonParseException e) {
            throw new IllegalArgumentException("Capability schema is not valid JSON", e);
        }
        if (raw == null || raw.schemaVersion != 1) {
            throw new IllegalArgumentException("Capability schemaVersion must be 1");
        }
        if (raw.capabilities == null || raw.capabilities.isEmpty()) {
            throw new IllegalArgumentException("Capability schema has no capabilities");
        }
        List<Capability> out = new ArrayList<>();
        Set<String> ids = new java.util.HashSet<>();
        for (RawCapability rc : raw.capabilities) {
            Capability c = validate(rc);
            if (!ids.add(c.id())) {
                throw new IllegalArgumentException("Duplicate capability id: " + c.id());
            }
            out.add(c);
        }
        return new CapabilityRegistry(out);
    }

    private static Capability validate(RawCapability rc) {
        if (rc == null || blank(rc.id) || blank(rc.name) || blank(rc.handler) || blank(rc.source) || rc.notes == null) {
            throw new IllegalArgumentException("Capability is missing a required field");
        }
        if (!rc.id.matches("[a-z][a-z0-9_]{1,63}")) {
            throw new IllegalArgumentException("Invalid capability id: " + rc.id);
        }
        if (!CATEGORIES.contains(rc.category) || !RISKS.contains(rc.risk)) {
            throw new IllegalArgumentException("Unknown category/risk on " + rc.id);
        }
        if (rc.risk.equals("HIGH") && rc.defaultEnabled) {
            throw new IllegalArgumentException("High-risk capability must default disabled: " + rc.id);
        }
        if (rc.cost == null) {
            throw new IllegalArgumentException("Missing cost on " + rc.id);
        }
        Cost cost = new Cost(rc.cost.mana, rc.cost.soulflow, rc.cost.cooldownTicks, rc.cost.minHealthFraction);
        List<String> traits = rc.requiredTraits == null ? List.of() : rc.requiredTraits;
        List<String> scopes = rc.worldScopes == null ? List.of() : rc.worldScopes;
        if (scopes.isEmpty() || scopes.stream().anyMatch(CapabilityRegistry::blank)) {
            throw new IllegalArgumentException("worldScopes must not be empty on " + rc.id);
        }
        String travel = rc.travelAbility == null ? "" : rc.travelAbility;
        if (!travel.isEmpty() && !travel.equals("instant") && !travel.equals("etherwarp")) {
            throw new IllegalArgumentException("Unknown travelAbility on " + rc.id);
        }
        if (!travel.isEmpty() && !traits.isEmpty()) {
            throw new IllegalArgumentException("Travel ability capability must use live TeleportItem checks, not traits: " + rc.id);
        }
        return new Capability(rc.id, rc.name, rc.category, rc.risk, rc.defaultEnabled, traits, travel, scopes, cost,
                rc.handler, rc.source, rc.notes);
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    public List<Capability> all() {
        return all;
    }

    public Optional<Capability> find(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    public int size() {
        return all.size();
    }

    private static final class Raw {
        int schemaVersion;
        List<RawCapability> capabilities;
    }

    private static final class RawCapability {
        String id;
        String name;
        String category;
        String risk;
        boolean defaultEnabled;
        List<String> requiredTraits;
        String travelAbility;
        List<String> worldScopes;
        RawCost cost;
        String handler;
        String source;
        String notes;
    }

    private static final class RawCost {
        float mana;
        float soulflow;
        int cooldownTicks;
        float minHealthFraction;
    }
}
