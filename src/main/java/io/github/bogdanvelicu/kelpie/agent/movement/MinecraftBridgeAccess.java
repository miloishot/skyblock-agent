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
import io.github.bogdanvelicu.kelpie.util.game.HandSwing;
import io.github.bogdanvelicu.kelpie.agent.build.BuildPlanner;
import io.github.bogdanvelicu.kelpie.agent.build.BuildTickExecutor;

/**
 * Dev/test-first Minecraft implementation of BridgeTickExecutor.Access. Uses only owned hotbar blocks, selects the
 * real slot, sets client look angles to the safe face geometry, requests one vanilla right-click, observes the real
 * level block state, then holds FORWARD briefly and observes real player position. Still must be wired to a real
 * routine/PathExecutor fallback; no teleport/block creation here.
 */
public final class MinecraftBridgeAccess implements BridgeTickExecutor.Access, BuildTickExecutor.Access {
    private final Object owner;
    private final int stepX, stepZ;
    private final Integer fixedTargetX, fixedTargetY, fixedTargetZ;
    private int targetX, targetY, targetZ;
    private int selectedSlot = -1;
    private final int[] used = new int[9];
    private BridgeGeometry.Placement current;
    private BridgePlacementSolver.Candidate candidate;
    private boolean pendingPlacement;
    private String selectedItemId;
    private int countBeforePlacement;
    private int alignOrdinal = -1;
    private boolean alignAimSent;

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
        this.targetX = targetSupportX; this.targetY = targetSupportY; this.targetZ = targetSupportZ;
    }
    /** Multi-block straight bridge: base is first air target support position; each ordinal advances by step. */
    public MinecraftBridgeAccess(Object owner, int baseTargetX, int baseTargetY, int baseTargetZ, int stepX, int stepZ) {
        if (owner == null || Math.abs(stepX) + Math.abs(stepZ) != 1) throw new IllegalArgumentException("owner/cardinal step required");
        this.owner = owner; this.stepX = stepX; this.stepZ = stepZ;
        this.fixedTargetX = baseTargetX; this.fixedTargetY = baseTargetY; this.fixedTargetZ = baseTargetZ;
        this.targetX = baseTargetX; this.targetY = baseTargetY; this.targetZ = baseTargetZ;
    }

    @Override public boolean alignForPlacement(int ordinal) {
        Minecraft mc = Minecraft.getInstance();
        if (fixedTargetX == null || mc.player == null) return true;
        int tx = fixedTargetX + stepX * ordinal, ty = fixedTargetY, tz = fixedTargetZ + stepZ * ordinal;
        if (mc.player.getY() < ty + 0.5) throw new IllegalStateException("player fell during bridge alignment");
        // Current dev multi-block direction is +Z; face the bridge direction and sneak to edge overhang.
        if (stepZ == 1) {
            if (mc.player.getZ() >= tz + 0.15) { InputManager.release(owner, InputKey.BACK); InputManager.release(owner, InputKey.FORWARD); return true; }
            if (alignOrdinal != ordinal) { alignOrdinal = ordinal; alignAimSent = false; }
            InputManager.hold(owner, InputKey.SNEAK);
            alignAimSent = true;
            if (ordinal == 0) {
                // Initial approach: PathExecutor arrived at the edge facing the bridge direction. Sneak forward to
                // the first overhang; aimAt will then turn back toward the support face before placing.
                InputManager.hold(owner, InputKey.FORWARD, 1);
                return false;
            }
            // Shift-bridge style: facing back at last placed block face, backpedal toward the next edge. Relative
            // eye-to-face offset is identical each block, so camera yaw/pitch stays stable, no per-block turn.
            InputManager.hold(owner, InputKey.BACK, 1);
            return false;
        }
        return true;
    }

    @Override public boolean prepareBlock(int ordinal) { return prepareFor(ordinal, null); }
    private boolean prepareFor(int ordinal, String requiredBlockId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (stack.isEmpty()) continue;
            String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            if (!BridgeInventoryPolicy.isKnownSafe(id)) continue;
            if (requiredBlockId != null && !requiredBlockId.equals(id)) continue;
            selectedSlot = slot;
            selectedItemId = id;
            countBeforePlacement = stack.getCount();
            // Live stack counts already reflect consumed blocks; never double-subtract a logical used counter.
            used[slot]++;
            InputManager.selectHotbar(slot);
            return true;
        }
        return false;
    }

    @Override public boolean alignForTarget(int ordinal, BuildPlanner.Target target) { return alignForPlacement(ordinal); }
    @Override public boolean prepareBlock(int ordinal, BuildPlanner.Target target) {
        return target != null && prepareFor(ordinal, target.blockId());
    }
    @Override public BridgeGeometry.Placement placementFor(int ordinal, BuildPlanner.Target target) { return placementFor(ordinal); }
    @Override public boolean blockPresent(int ordinal, BuildPlanner.Target target, BridgeGeometry.Placement placement) { return blockPresent(ordinal, placement); }

    @Override public BridgeGeometry.Placement placementFor(int ordinal) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        BlockPos feet = mc.player.blockPosition();
        int tx, ty, tz;
        if (fixedTargetX != null) { tx = fixedTargetX + stepX * ordinal; ty = fixedTargetY; tz = fixedTargetZ + stepZ * ordinal; }
        else { tx = feet.getX() + stepX; ty = feet.getY() - 1; tz = feet.getZ() + stepZ; }
        targetX = tx; targetY = ty; targetZ = tz;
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
        // Smooth camera only: RotationManager owns the turn; never direct-set yaw/pitch on the player.
        RotationManager.lookAt(owner, new net.minecraft.world.phys.Vec3(candidate.hitX(), candidate.hitY(), candidate.hitZ()),
                RotationManager.PRIORITY_AIM, 25.0f);
    }

    @Override public void requestPlace(int ordinal) {
        if (selectedSlot < 0) return;
        // Deferred until blockPresent observes the camera has settled on the solved face.
        pendingPlacement = selectedSlot >= 0 && candidate != null;
    }

    @Override public boolean blockPresent(int ordinal, BridgeGeometry.Placement placement) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        if (pendingPlacement) {
            if (!RotationManager.isOnTarget(2.0f)) return false;
            pendingPlacement = false;
            InputManager.selectHotbar(selectedSlot);
            Direction direction = Direction.valueOf(candidate.face().name());
            BlockHitResult hit = new BlockHitResult(new net.minecraft.world.phys.Vec3(candidate.hitX(), candidate.hitY(), candidate.hitZ()),
                    direction, new BlockPos(candidate.supportX(), candidate.supportY(), candidate.supportZ()), false);
            var result = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
            HandSwing.afterUse(mc.player, result);
        }
        boolean present = !mc.level.getBlockState(new BlockPos(targetX, targetY, targetZ)).isAir();
        if (present) {
            int after = mc.player == null ? -1 : (mc.player.getInventory().getItem(selectedSlot).isEmpty() ? 0
                    : mc.player.getInventory().getItem(selectedSlot).getCount());
            io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent bridge-probe] target-present item={} countBefore={} countAfter={}", selectedItemId, countBeforePlacement, after);
            // Placement must consume a real held block; a pre-existing target or failed consume never counts as success.
            if (after < 0 || after >= countBeforePlacement) return false;
        }
        return present;
    }

    @Override public void requestStep(int ordinal, BridgeGeometry.Placement placement) {
        InputManager.hold(owner, InputKey.BACK, 12);
    }

    @Override public boolean standingOn(int ordinal, BridgeGeometry.Placement placement) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) return false;
        boolean standing = !mc.level.getBlockState(new BlockPos(targetX, targetY, targetZ)).isAir()
                && Math.abs(p.getX() - placement.stepX()) < 0.30 && Math.abs(p.getZ() - placement.stepZ()) < 0.30
                && Math.abs(p.getY() - placement.stepY()) < 0.4;
        if (standing) InputManager.release(owner, InputKey.BACK);
        return standing;
    }

    @Override public void releaseAll(String reason) {
        InputManager.releaseAll(owner);
        RotationManager.cancelAll(owner);
        InputManager.release(owner, InputKey.FORWARD);
        InputManager.release(owner, InputKey.BACK);
        pendingPlacement = false;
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
                // Clip a hair inside the support: ending exactly on the face plane can report MISS due to floating precision.
                var to = new net.minecraft.world.phys.Vec3(hx - face.dx * 0.02, hy - face.dy * 0.02, hz - face.dz * 0.02);
                var hit = mc.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
                if (!(hit instanceof BlockHitResult b) || hit.getType() != HitResult.Type.BLOCK) {
                    io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent bridge-probe] clip-miss face={} hitType={}", face.name(), hit.getType());
                    return false;
                }
                int sx = tx - face.dx, sy = ty - face.dy, sz = tz - face.dz;
                Direction expectedDir = Direction.valueOf(face.name());
                io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent bridge-probe] clip face={} expectedSupport=({},{},{}) expectedDir={} actualBlock={} actualDir={} loc={}",
                        face.name(), sx, sy, sz, expectedDir, b.getBlockPos(), b.getDirection(), b.getLocation());
                return b.getBlockPos().equals(new BlockPos(sx,sy,sz)) && b.getDirection() == expectedDir;
            }
        };
        double ex = mc.player.getX(), ey = mc.player.getY() + 1.62, ez = mc.player.getZ();
        BridgePlacementSolver.Result result = BridgePlacementSolver.solve(ex,ey,ez,tx,ty,tz,4.5,probe);
        if (!result.found()) io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent bridge-probe] solver failed reason={} eye=({},{},{}) target=({},{},{})",
                result.reason(), ex, ey, ez, tx, ty, tz);
        if (!result.found()) return null;
        BridgePlacementSolver.Candidate c = result.candidate();
        double hx = c.hitX(), hz = c.hitZ();
        // Keep back-facing yaw exactly along the bridge axis: slide the face hit point laterally to the player's
        // own eye column (clamped inside the face). Otherwise backpedal drifts sideways off the one-wide bridge.
        if (c.face() == BridgePlacementSolver.Face.NORTH || c.face() == BridgePlacementSolver.Face.SOUTH)
            hx = Math.max(c.supportX() + 0.15, Math.min(c.supportX() + 0.85, ex));
        if (c.face() == BridgePlacementSolver.Face.WEST || c.face() == BridgePlacementSolver.Face.EAST)
            hz = Math.max(c.supportZ() + 0.15, Math.min(c.supportZ() + 0.85, ez));
        double d = Math.sqrt((hx-ex)*(hx-ex) + (c.hitY()-ey)*(c.hitY()-ey) + (hz-ez)*(hz-ez));
        return new BridgePlacementSolver.Candidate(c.face(), c.supportX(), c.supportY(), c.supportZ(), hx, c.hitY(), hz, d);
    }
}
