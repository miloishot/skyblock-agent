package io.github.bogdanvelicu.kelpie.agent.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** Real container-menu action adapter: reads the observed screen title + slot names, gates by MenuActionSelector, then sends one vanilla PICKUP click. */
public final class MinecraftMenuAccess {
    private MinecraftMenuAccess() { }
    public static MenuActionSelector.Decision clickVerifiedSlot(Minecraft mc, String expectedTitle, int expectedSlot, String expectedItem) {
        if (mc == null || mc.player == null || mc.gameMode == null) return new MenuActionSelector.Decision(false, -1, "missing_client_or_player");
        if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)) return new MenuActionSelector.Decision(false, -1, "no_container_screen_open");
        Map<Integer,String> items = new HashMap<>();
        for (int i = 0; i < mc.player.containerMenu.slots.size(); i++) {
            ItemStack stack = mc.player.containerMenu.slots.get(i).getItem();
            if (!stack.isEmpty()) items.put(i, stack.getHoverName().getString());
        }
        MenuActionSelector.Decision decision = MenuActionSelector.select(screen.getTitle().getString(), items, expectedTitle, expectedSlot, expectedItem);
        if (decision.allowed()) {
            mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, decision.slot(), 0, ContainerInput.PICKUP, mc.player);
        }
        return decision;
    }
}
