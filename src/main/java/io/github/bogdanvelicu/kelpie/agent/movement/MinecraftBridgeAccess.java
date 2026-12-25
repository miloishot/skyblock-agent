package io.github.bogdanvelicu.kelpie.agent.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import io.github.bogdanvelicu.kelpie.util.input.InputKey;
import io.github.bogdanvelicu.kelpie.util.input.InputManager;
import io.github.bogdanvelicu.kelpie.util.rotation.RotationManager;

/**
 * Dev/test-first Minecraft implementation of BridgeTickExecutor.Access. Uses only owned hotbar blocks, selects the
 * real slot, sets client look angles to the safe face geometry, requests one vanilla right-click, observes the real
 * level block state, then holds FORWARD briefly and observes real player position. Still must be wired to a real
 * routine/PathExecutor fallback; no teleport/block creation here.
 */
public final class MinecraftBridgeAccess implements BridgeTickExecutor.Access {
    private final Object owner;
    private final int stepX, stepZ;
    private int selectedSlot = -1;
    private final int[] used = new int[9];
    private BridgeGeometry.Placement current;

    public MinecraftBridgeAccess(Object owner, int stepX, int stepZ) {
        if (owner == null || Math.abs(stepX) + Math.abs(stepZ) != 1) throw new IllegalArgumentException("owner/cardinal step required");
        this.owner = owner; this.stepX = stepX; this.stepZ = stepZ;
    }

    @Override public boolean prepareBlock(int ordinal) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (stack.isEmpty() || stack.getCount() <= used[slot]) continue;
            String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            if (!BridgeInventoryPolicy.isKnownSafe(id)) continue;
            selectedSlot = slot;
            used[slot]++;
            InputManager.selectHotbar(slot);
            return true;
        }
        return false;
    }

    @Override public BridgeGeometry.Placement placementFor(int ordinal) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        BlockPos feet = mc.player.blockPosition();
        current = BridgeGeometry.next(feet.getX(), feet.getY(), feet.getZ(), stepX, stepZ, 1.62);
        return current;
    }

    @Override public void aimAt(int ordinal, BridgeGeometry.Placement placement) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        // Direct client look for the dev adapter; vanilla sends the rotation with the interaction packet.
        mc.player.setYRot(placement.yawDegrees());
        mc.player.setXRot(placement.pitchDegrees());
    }

    @Override public void requestPlace(int ordinal) {
        if (selectedSlot < 0) return;
        InputManager.selectHotbar(selectedSlot);
        InputManager.rightClick(owner);
    }

    @Override public boolean blockPresent(int ordinal, BridgeGeometry.Placement placement) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        return !mc.level.getBlockState(new BlockPos(placement.supportX(), placement.supportY(), placement.supportZ())).isAir();
    }

    @Override public void requestStep(int ordinal, BridgeGeometry.Placement placement) {
        InputManager.hold(owner, InputKey.FORWARD, 12);
    }

    @Override public boolean standingOn(int ordinal, BridgeGeometry.Placement placement) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) return false;
        boolean standing = Math.abs(p.getX() - placement.stepX()) < 0.35 && Math.abs(p.getZ() - placement.stepZ()) < 0.35
                && Math.abs(p.getY() - placement.stepY()) < 0.4;
        if (standing) InputManager.release(owner, InputKey.FORWARD);
        return standing;
    }

    @Override public void releaseAll(String reason) {
        InputManager.releaseAll(owner);
        RotationManager.cancelAll(owner);
        InputManager.release(owner, InputKey.FORWARD);
    }
}
