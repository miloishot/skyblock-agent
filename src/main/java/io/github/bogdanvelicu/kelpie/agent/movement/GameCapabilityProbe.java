package io.github.bogdanvelicu.kelpie.agent.movement;

import io.github.bogdanvelicu.kelpie.agent.SkyAgentAddon;
import io.github.bogdanvelicu.kelpie.util.hypixel.AreaRules;
import io.github.bogdanvelicu.kelpie.util.hypixel.HypixelUtil;
import io.github.bogdanvelicu.kelpie.util.hypixel.ManaTracker;
import io.github.bogdanvelicu.kelpie.util.path.TeleportItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import java.util.Map;
import java.util.Set;

/**
 * Game-side observation adapter for the Task 8 bridge. It reads the actual hotbar lore through {@link TeleportItem#find},
 * live SkyBlock mana/health action-bar trackers, player health and Hypixel area rules. It does not perform any click,
 * input or network action; PathExecutor uses its {@link #check} result to gate existing travel planning/execution.
 */
public final class GameCapabilityProbe {
    private static final CapabilityRegistry REGISTRY = CapabilityRegistry.loadBundled();

    private GameCapabilityProbe() {
    }

    public static ResourceModel.Check check(String capabilityId, LocalPlayer player) {
        if (player == null) {
            return ResourceModel.Check.no("no_player");
        }
        LiveCapabilityProbe.Source src = source(player);
        CapabilityBridge bridge = new CapabilityBridge(REGISTRY, SkyAgentAddon.config().movementCapabilities);
        String scope = LiveCapabilityProbe.safeScope(src, HypixelUtil.onHypixel(), AreaRules.abilitiesWork());
        return bridge.check(capabilityId, LiveCapabilityProbe.observe(src), scope);
    }

    static LiveCapabilityProbe.Source source(LocalPlayer player) {
        return new LiveCapabilityProbe.Source() {
            @Override
            public String worldScope() {
                return HypixelUtil.area();
            }

            @Override
            public TeleportItem teleportItem() {
                return TeleportItem.find();
            }

            @Override
            public float health() {
                return player.getHealth();
            }

            @Override
            public float maxHealth() {
                return player.getMaxHealth();
            }

            @Override
            public int mana() {
                return ManaTracker.mana();
            }

            @Override
            public int maxMana() {
                return ManaTracker.max();
            }

            @Override
            public int soulflow() {
                // No verified live Soulflow reader exists in Kelpie; unknown is treated as zero, never assumed.
                return -1;
            }

            @Override
            public int maxSoulflow() {
                return -1;
            }

            @Override
            public Map<String, Integer> cooldowns() {
                // No live cooldown tracker for these abilities yet; no cooldown is claimed. New item abilities are disabled.
                return Map.of();
            }

            @Override
            public Set<String> itemTraits() {
                // Traits for new item abilities come only from a future verified lore reader; unknown stays unavailable.
                return Set.of();
            }
        };
    }
}
