package io.github.bogdanvelicu.kelpie.agent.movement;

import io.github.bogdanvelicu.kelpie.util.path.TeleportItem;

import java.util.Map;
import java.util.Set;

/**
 * Turns raw live readings into a safe {@link ResourceModel.Observation}. Pure and testable: the game adapter supplies
 * values; unknown mana/Soulflow/health is represented conservatively (0 available or no observation), never guessed.
 */
public final class LiveCapabilityProbe {
    private LiveCapabilityProbe() {
    }

    /** Raw readings from the game layer. Unknown integer resources use -1; absent items/traits use null/empty. */
    public interface Source {
        String worldScope();
        TeleportItem teleportItem();
        float health();
        float maxHealth();
        int mana();
        int maxMana();
        int soulflow();
        int maxSoulflow();
        Map<String, Integer> cooldowns();
        Set<String> itemTraits();
    }

    /** Null when health is unusable; otherwise a validated observation with conservative unknown-resource handling. */
    public static ResourceModel.Observation observe(Source src) {
        if (src == null) {
            return null;
        }
        float maxHealth = src.maxHealth();
        float health = src.health();
        if (!(maxHealth > 0) || !Float.isFinite(maxHealth) || !Float.isFinite(health)) {
            return null;
        }
        health = Math.clamp(health, 0f, maxHealth);
        int maxMana = Math.max(0, src.maxMana());
        int mana = src.mana() < 0 ? 0 : Math.clamp(src.mana(), 0, Math.max(maxMana, src.mana()));
        maxMana = Math.max(maxMana, mana);
        int maxSoulflow = Math.max(0, src.maxSoulflow());
        int soulflow = src.soulflow() < 0 ? 0 : Math.clamp(src.soulflow(), 0, Math.max(maxSoulflow, src.soulflow()));
        maxSoulflow = Math.max(maxSoulflow, soulflow);
        return new ResourceModel.Observation(health, maxHealth, mana, maxMana, soulflow, maxSoulflow,
                src.cooldowns() == null ? Map.of() : src.cooldowns(),
                src.itemTraits() == null ? Set.of() : src.itemTraits(), src.teleportItem());
    }

    /** Conservative bridge scope: only normal Hypixel SkyBlock where abilities work; unknown/blocked stays unavailable. */
    public static String safeScope(Source src, boolean onHypixel, boolean abilitiesWork) {
        if (src == null || !onHypixel || !abilitiesWork) {
            return "outside_skyblock";
        }
        String raw = src.worldScope();
        return raw == null || raw.isBlank() ? "outside_skyblock" : "skyblock";
    }
}
