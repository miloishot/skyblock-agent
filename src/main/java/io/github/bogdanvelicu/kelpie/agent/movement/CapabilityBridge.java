package io.github.bogdanvelicu.kelpie.agent.movement;

import io.github.bogdanvelicu.kelpie.util.path.TeleportItem;
import io.github.bogdanvelicu.kelpie.util.path.TravelAbility;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Safe availability gate over {@link CapabilityRegistry} and {@link ResourceModel}. It returns the exact existing
 * Kelpie {@link TravelAbility} implementations (InstantTransmission / Etherwarp) when allowed, leaving path planning
 * and flight in TravelPlanner/FlightPilot untouched. No live input is synthesized here.
 */
public final class CapabilityBridge {
    private final CapabilityRegistry registry;
    private final ResourceModel resources = new ResourceModel();
    private final Map<String, Boolean> enabledOverrides;

    public CapabilityBridge(CapabilityRegistry registry, Map<String, Boolean> enabledOverrides) {
        this.registry = registry;
        this.enabledOverrides = enabledOverrides == null ? Map.of() : Map.copyOf(enabledOverrides);
    }

    public CapabilityRegistry registry() {
        return registry;
    }

    public boolean enabled(CapabilityRegistry.Capability capability) {
        return enabledOverrides.getOrDefault(capability.id(), capability.defaultEnabled());
    }

    public ResourceModel.Check check(String capabilityId, ResourceModel.Observation obs, String worldScope) {
        CapabilityRegistry.Capability capability = registry.find(capabilityId).orElse(null);
        if (capability == null) {
            return ResourceModel.Check.no("unknown_capability");
        }
        if (!enabled(capability)) {
            return ResourceModel.Check.no("capability_disabled");
        }
        if (!capability.worksIn(worldScope)) {
            return ResourceModel.Check.no("wrong_world_scope");
        }
        if (obs == null) {
            return ResourceModel.Check.no("no_resources");
        }
        if (capability.hasTravelImplementation()) {
            TeleportItem item = obs.teleportItem();
            if (item == null) {
                return ResourceModel.Check.no("missing_travel_item");
            }
            if (capability.travelAbility().equals("instant") && !item.hasInstant()) {
                return ResourceModel.Check.no("missing_travel_item");
            }
            if (capability.travelAbility().equals("etherwarp") && !item.hasEtherwarp()) {
                return ResourceModel.Check.no("missing_travel_item");
            }
        } else {
            for (String trait : capability.requiredTraits()) {
                if (!obs.itemTraits().contains(trait)) {
                    return ResourceModel.Check.no("missing_item");
                }
            }
        }
        CapabilityRegistry.Cost cost = capability.hasTravelImplementation() ? travelCost(capability, obs.teleportItem())
                : capability.cost();
        return resources.check(obs, cost, capabilityId);
    }

    /**
     * The subset of Kelpie's own {@link TravelAbility#of(TeleportItem)} permitted right now. A disabled/high-risk
     * ability or one with missing/insufficient resources is omitted; no replacement planner or substitute ability is
     * invented. Unknown lore parses to an item without the corresponding capability and is therefore unavailable.
     */
    public List<TravelAbility> allowedTravelAbilities(ResourceModel.Observation obs, String worldScope) {
        List<TravelAbility> out = new ArrayList<>();
        if (obs == null || obs.teleportItem() == null) {
            return out;
        }
        for (TravelAbility ability : TravelAbility.of(obs.teleportItem())) {
            String id = ability.name().equals("Instant Transmission") ? "aote_instant"
                    : ability.name().equals("Etherwarp") ? "aotv_etherwarp" : "";
            if (!id.isEmpty() && check(id, obs, worldScope).available()) {
                out.add(ability);
            }
        }
        return List.copyOf(out);
    }

    private static CapabilityRegistry.Cost travelCost(CapabilityRegistry.Capability capability, TeleportItem item) {
        float mana = capability.travelAbility().equals("instant") ? (float) item.instantMana()
                : (float) item.etherMana();
        CapabilityRegistry.Cost base = capability.cost();
        return new CapabilityRegistry.Cost(mana, base.soulflow(), base.cooldownTicks(), base.minHealthFraction());
    }
}
