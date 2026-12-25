package io.github.bogdanvelicu.kelpie.agent.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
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
    private final Integer fixedTargetX, fixedTargetY, fixedTargetZ;
    private int selectedSlot = -1;
    private final int[] used = new int[9];
    private BridgeGeometry.Placement current;
    private BridgePlacementSolver.Candidate candidate;

    public MinecraftBridgeAccess(Object owner, int stepX, int stepZ) {
        if (owner == null || Math.abs(stepX) + Math.abs(stepZ) != 1) throw new IllegalArgumentException("owner/cardinal step required");
        this.owner = owner; this.stepX = stepX; this.stepZ = stepZ;
        this.fixedTargetX = null; this.fixedTargetY = null; this.fixedTargetZ = null;
    }
    /** Fixed planned support target (e.g. edge overhang where player.blockPosition is no longer the support block). */
    public MinecraftBridgeAccess(Object owner, int targetSupportX, int targetSupportY, int targetSupportZ) {
        if (owner == null) throw new IllegalArgumentException("owner required");
        this.owner = owner; this.stepX = 0; this.stepZ = 1;
        this.fixedTargetX = targetSupportX; this.fixedTargetY = targetSupportY; this.fixedTargetZ = targetSupportZ;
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
        int tx, ty, tz;
        if (fixedTargetX != null) { tx = fixedTargetX; ty = fixedTargetY; tz = fixedTargetZ; }
        else { tx = feet.getX() + stepX; ty = feet.getY() - 1; tz = feet.getZ() + stepZ; }
        candidate = solveRealFace(mc, tx, ty, tz);
        current = new BridgeGeometry.Placement(candidate == null ? tx : candidate.supportX(), candidate == null ? ty : candidate.supportY(),
                candidate == null ? tz : candidate.supportZ(), candidate == null ? 0 : candidate.hitX(), candidate == null ? 0 : candidate.hitY(),
                candidate == null ? 0 : candidate.hitZ(), 0, 0, tx + 0.5, ty + 1.0, tz + 0.5);
        if (candidate == null) return null;
        return current;
    }

    @Override public void aimAt(int ordinal, BridgeGeometry.Placement placement) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (candidate == null) return;
        double ex = mc.player.getX(), ey = mc.player.getY() + 1.62, ez = mc.player.getZ();
        double dx = candidate.hitX() - ex, dy = candidate.hitY() - ey, dz = candidate.hitZ() - ez;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) Math.max(-90, Math.min(90, -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx*dx + dz*dz)))));
        mc.player.setYRot(yaw); mc.player.setXRot(pitch);
    }

    @Override public void requestPlace(int ordinal) {
        if (selectedSlot < 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (selectedSlot < 0 || candidate == null || mc.player == null) return;
        InputManager.selectHotbar(selectedSlot);
        Direction direction = Direction.valueOf(candidate.face().name());
        BlockHitResult hit = new BlockHitResult(new net.minecraft.world.phys.Vec3(candidate.hitX(), candidate.hitY(), candidate.hitZ()),
                direction, new BlockPos(candidate.supportX(), candidate.supportY(), candidate.supportZ()), false);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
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

    /** Real level probe + geometric hit-ray check used by BridgePlacementSolver before any vanilla useItemOn. */
    private BridgePlacementSolver.Candidate solveRealFace(Minecraft mc, int tx, int ty, int tz) {
        BridgePlacementSolver.Probe probe = new BridgePlacementSolver.Probe() {
            public boolean solidSupport(int x,int y,int z) {
                var state = mc.level.getBlockState(new BlockPos(x,y,z));
                return !state.isAir() && state.isSolid();
            }
            public boolean replaceableTarget(int x,int y,int z) { return mc.level.getBlockState(new BlockPos(x,y,z)).isAir(); }
            public boolean entityCollisionAtTarget(int x,int y,int z) {
                return !mc.level.getEntitiesOfClass(Entity.class, new AABB(x,y,z,x+1,y+1,z+1)).isEmpty();
            }
            public boolean clearRay(double ex,double ey,double ez,double hx,double hy,double hz,BridgePlacementSolver.Face face) {
                var from = new net.minecraft.world.phys.Vec3(ex,ey,ez);
                var hit = mc.level.clip(new ClipContext(from, new net.minecraft.world.phys.Vec3(hx,hy,hz), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
                if (!(hit instanceof BlockHitResult b) || hit.getType() != HitResult.Type.BLOCK) return false;
                int sx = tx - face.dx, sy = ty - face.dy, sz = tz - face.dz;
                return b.getBlockPos().equals(new BlockPos(sx,sy,sz)) && b.getDirection() == Direction.valueOf(face.name());
            }
        };
        double ex = mc.player.getX(), ey = mc.player.getY() + 1.62, ez = mc.player.getZ();
        BridgePlacementSolver.Result result = BridgePlacementSolver.solve(ex,ey,ez,tx,ty,tz,4.5,probe);
        if (!result.found()) io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent bridge-probe] solver failed reason={} eye=({},{},{}) target=({},{},{})",
                result.reason(), ex, ey, ez, tx, ty, tz);
        return result.found() ? result.candidate() : null;
    }
}
