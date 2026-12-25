package io.github.bogdanvelicu.kelpie.agent.world;

import io.github.bogdanvelicu.kelpie.agent.memory.AccountReadings;
import io.github.bogdanvelicu.kelpie.agent.memory.AccountScanner;
import io.github.bogdanvelicu.kelpie.agent.memory.ProfileSnapshot;
import io.github.bogdanvelicu.kelpie.util.game.ItemUtil;
import io.github.bogdanvelicu.kelpie.util.hypixel.HypixelUtil;
import io.github.bogdanvelicu.kelpie.util.hypixel.ManaTracker;
import io.github.bogdanvelicu.kelpie.util.hypixel.SkyblockIsland;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Passive read-only game adapter for Task 10. It only reads existing player/inventory/scoreboard state; it never opens
 * a screen, sends a packet, chats, clicks or asserts a default when a reader has no data. Readers not yet implemented
 * stay null and therefore UNKNOWN in the resulting snapshot.
 */
public final class GameAccountReader {
    private GameAccountReader() {
    }

    public static ProfileSnapshot passiveSnapshot(Instant observedAt) {
        return AccountScanner.scan(read(Minecraft.getInstance()), observedAt);
    }

    public static AccountReadings read(Minecraft mc) {
        AccountReadings r = new AccountReadings();
        if (mc == null) {
            return r;
        }
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            return r;
        }
        ServerData server = mc.getCurrentServer();
        r.server = HypixelUtil.onHypixel() ? "hypixel" : mc.hasSingleplayerServer() ? "singleplayer"
                : server != null && server.ip != null ? server.ip : null;
        String area = safe(HypixelUtil.area());
        String subArea = safe(HypixelUtil.subArea());
        r.area = area;
        r.subArea = subArea;
        if (area != null) {
            SkyblockIsland island = SkyblockIsland.of(area);
            r.island = island != null ? island.label() : area.toLowerCase().contains("your island") ? "Private Island" : null;
        }
        r.coords = new ProfileSnapshot.Coordinates(p.getX(), p.getY(), p.getZ());
        double purse = HypixelUtil.purse();
        r.purse = Double.isFinite(purse) && purse >= 0 ? purse : null;
        r.coins = null; // no separate live coins reader; never copy a guessed purse value
        r.hotbar = itemList(p, 0, 8);
        r.inventory = itemList(p, 9, 35);
        r.equipment = null;
        r.pet = null;
        r.health = Float.isFinite(p.getHealth()) && p.getHealth() >= 0 ? p.getHealth() : null;
        int mana = ManaTracker.mana();
        int maxMana = ManaTracker.max();
        r.mana = mana >= 0 ? mana : null;
        r.maxMana = maxMana > 0 ? maxMana : null;
        r.effects = null;
        List<String> sidebar = HypixelUtil.sidebarLines();
        r.sidebar = sidebar == null ? null : new ArrayList<>(sidebar);
        r.tab = null;
        r.visibleEntities = null;
        r.screen = null;
        r.chat = null;
        r.minionIndicators = null;
        r.cooldowns = null;
        return r;
    }

    private static List<ProfileSnapshot.ItemInfo> itemList(LocalPlayer p, int from, int to) {
        List<ProfileSnapshot.ItemInfo> items = new ArrayList<>();
        for (int slot = from; slot <= to; slot++) {
            ItemStack stack = p.getInventory().getItem(slot);
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            items.add(new ProfileSnapshot.ItemInfo(slot, ItemUtil.name(stack), ItemUtil.lore(stack)));
        }
        return items;
    }

    private static String safe(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
