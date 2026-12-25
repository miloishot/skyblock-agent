package io.github.bogdanvelicu.kelpie.agent.movement;

import io.github.bogdanvelicu.kelpie.util.path.TeleportItem;

import java.util.Map;
import java.util.Set;

/**
 * Pure snapshot of the resources that gate movement abilities. The live layer (inventory/lore/status) is responsible
 * for supplying real values; unknown items must be represented by an empty trait set / null TeleportItem, never guessed.
 */
public final class ResourceModel {
    public record Observation(float health, float maxHealth, float mana, float maxMana, float soulflow, float maxSoulflow,
                              Map<String, Integer> cooldowns, Set<String> itemTraits, TeleportItem teleportItem) {
        public Observation {
            finiteNonNegative(health, "health");
            if (!(maxHealth > 0) || !Float.isFinite(maxHealth) || health > maxHealth + 0.001f) {
                throw new IllegalArgumentException("health must be within finite maxHealth");
            }
            finiteNonNegative(mana, "mana");
            finiteNonNegative(maxMana, "maxMana");
            finiteNonNegative(soulflow, "soulflow");
            finiteNonNegative(maxSoulflow, "maxSoulflow");
            cooldowns = cooldowns == null ? Map.of() : Map.copyOf(cooldowns);
            itemTraits = itemTraits == null ? Set.of() : Set.copyOf(itemTraits);
            for (Integer ticks : cooldowns.values()) {
                if (ticks == null || ticks < 0) {
                    throw new IllegalArgumentException("cooldowns must be non-negative");
                }
            }
        }

        public float healthFraction() {
            return health / maxHealth;
        }

        public int cooldown(String capabilityId) {
            return cooldowns.getOrDefault(capabilityId, 0);
        }

        private static void finiteNonNegative(float value, String name) {
            if (!Float.isFinite(value) || value < 0) {
                throw new IllegalArgumentException(name + " must be finite and non-negative");
            }
        }
    }

    public record Check(boolean available, String reason) {
        public static Check ok() {
            return new Check(true, "ok");
        }

        public static Check no(String reason) {
            return new Check(false, reason);
        }
    }

    /** Health/mana/Soulflow/cooldown gate only; item and scope checks belong to {@link CapabilityBridge}. */
    public Check check(Observation obs, CapabilityRegistry.Cost cost, String capabilityId) {
        if (obs == null) {
            return Check.no("no_resources");
        }
        if (obs.healthFraction() < cost.minHealthFraction()) {
            return Check.no("low_health");
        }
        if (obs.cooldown(capabilityId) > 0) {
            // cost.cooldownTicks() is the cooldown an activation starts; only an observed remaining cooldown blocks.
            return Check.no("cooldown");
        }
        if (obs.mana() + 0.0001f < cost.mana()) {
            return Check.no("low_mana");
        }
        if (obs.soulflow() + 0.0001f < cost.soulflow()) {
            return Check.no("low_soulflow");
        }
        return Check.ok();
    }
}
