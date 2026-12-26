package io.github.bogdanvelicu.kelpie.agent.movement;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Pure hotbar source selection for bridging: only known full-cube non-gravity non-hazard items may be consumed. */
public final class BridgeInventoryPolicy {
    /** Conservative allowlist of ordinary full-cube bridge blocks; unknown/custom/gravity/hazard items never qualify. */
    private static final Set<String> KNOWN_SAFE = Set.of("minecraft:stone", "minecraft:cobblestone", "minecraft:oak_planks",
            "minecraft:spruce_planks", "minecraft:birch_planks", "minecraft:dirt", "minecraft:grass_block", "minecraft:deepslate",
            "minecraft:andesite", "minecraft:diorite", "minecraft:granite", "minecraft:coarse_dirt");
    public record Slot(int hotbarSlot, String itemId, int count, boolean fullCubeSolid, boolean placeable,
                       boolean gravityBlock, boolean hazardOrFluid) {
        public Slot {
            if (hotbarSlot < 0 || hotbarSlot > 8 || itemId == null || itemId.isBlank() || count < 0)
                throw new IllegalArgumentException("slot invalid");
        }
    }
    public record Selection(boolean enough, int usableCount, List<Slot> sourceSlots, String reason) {
        public Selection { sourceSlots = List.copyOf(sourceSlots); }
    }
    private BridgeInventoryPolicy() { }
    public static boolean isKnownSafe(String itemId) { return itemId != null && KNOWN_SAFE.contains(itemId); }
    public static Selection select(List<Slot> hotbar, int requiredBlocks, int reserveBlocks) {
        if (hotbar == null || requiredBlocks < 1 || reserveBlocks < 0) return new Selection(false, 0, List.of(), "invalid_inventory_or_requirement");
        List<Slot> usable = new ArrayList<>();
        int total = 0;
        for (Slot s : hotbar) {
            if (KNOWN_SAFE.contains(s.itemId()) && s.fullCubeSolid() && s.placeable() && !s.gravityBlock() && !s.hazardOrFluid() && s.count() > 0) {
                usable.add(s);
                total += s.count();
            }
        }
        long need = (long) requiredBlocks + reserveBlocks;
        if (total < need) return new Selection(false, total, usable, "insufficient_safe_hotbar_blocks");
        return new Selection(true, total, usable, "safe_hotbar_blocks_available");
    }
}
