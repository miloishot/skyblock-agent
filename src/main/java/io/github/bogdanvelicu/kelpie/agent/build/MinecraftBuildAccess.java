package io.github.bogdanvelicu.kelpie.agent.build;

import io.github.bogdanvelicu.kelpie.agent.movement.BridgeGeometry;
import io.github.bogdanvelicu.kelpie.agent.movement.BridgeInventoryPolicy;
import io.github.bogdanvelicu.kelpie.agent.movement.BridgePlacementSolver;
import io.github.bogdanvelicu.kelpie.agent.movement.FlyToStand;
import io.github.bogdanvelicu.kelpie.util.input.InputManager;
import io.github.bogdanvelicu.kelpie.util.path.Goal;
import io.github.bogdanvelicu.kelpie.util.path.PathExecutor;
import io.github.bogdanvelicu.kelpie.util.rotation.RotationManager;
import io.github.bogdanvelicu.kelpie.util.game.HandSwing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * General blueprint placement Access: for each target, choose a reachable pre-validated standing block, navigate with
 * normal PathExecutor, solve an exposed support face with a clear real level ray from the actual eye, aim smoothly,
 * send one vanilla useItemOn, and count success only after the exact target block appears and the held stack decreases.
 * It never steps onto the placed block (advanceWithoutStepping), teleports, or fabricates inventory.
 */
public final class MinecraftBuildAccess implements BuildTickExecutor.Access {
    private final Object owner;
    private PathExecutor path;
    private FlyToStand flyToStand;
    private List<BlockPos> plannedStands = List.of();
    private Set<BlockPos> planTargetCells = Set.of();
    @Override public void prepareForPlan(List<BuildPlanner.Target> targets) {
        java.util.HashSet<BlockPos> cells = new java.util.HashSet<>();
        if (targets != null) for (BuildPlanner.Target t : targets) cells.add(new BlockPos(t.x(), t.y(), t.z()));
        planTargetCells = Set.copyOf(cells);
    }
    private BuildPlanner.Target plannedTarget;
    private BridgePlacementSolver.Candidate candidate;
    private boolean atPosition, pendingPlacement;
    private int targetX, targetY, targetZ;
    private int selectedSlot = -1, countBefore = -1;
    private String targetBlockId;

    public MinecraftBuildAccess(Object owner) {
        if (owner == null) throw new IllegalArgumentException("owner required");
        this.owner = owner;
    }

    @Override public boolean alignForTarget(int ordinal, BuildPlanner.Target target) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || target == null) return false;
        if (atPosition && target.equals(plannedTarget) && candidate != null) return true;
        if (flyToStand != null) {
            FlyToStand.Progress fp = flyToStand.tick();
            if (fp.status() == FlyToStand.Status.RUNNING) return false;
            flyToStand = null;
            if (fp.status() == FlyToStand.Status.FAILED)
                throw new IllegalStateException("fly_to_stand_failed:" + fp.reason());
            candidate = solveFlexible(mc, target, eyeX(mc.player), eyeY(mc.player), eyeZ(mc.player));
            if (candidate == null) throw new IllegalStateException("no_clear_face_after_flight_to_stand");
            atPosition = true;
            io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent build] landed by flight at {} for target=({},{},{}) face={}",
                    mc.player.blockPosition().toShortString(), target.x(), target.y(), target.z(), candidate.face());
            return true;
        }
        if (path != null) {
            if (!path.isDone()) return false;
            String failure = path.failure();
            boolean arrived = path.hasArrived();
            path = null;
            if (!arrived) {
                if (FlyToStand.mayFly(mc.player)) {
                    BlockPos flyStand = chooseFlightStand(mc, plannedStands);
                    if (flyStand == null) throw new IllegalStateException("stand_path_failed_and_no_valid_flight_stand:" + failure);
                    path = null;
                    flyToStand = new FlyToStand(owner, flyStand);
                    io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent build] walking stand path failed ({}); granted flight fallback to stand {} for target=({},{},{})",
                            failure, flyStand.toShortString(), target.x(), target.y(), target.z());
                    return false;
                }
                throw new IllegalStateException("stand_path_failed: " + failure);
            }
            candidate = solveFlexible(mc, target, eyeX(mc.player), eyeY(mc.player), eyeZ(mc.player));
            if (candidate == null) {
                io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent build] arrival solver failed reason=no_exposed_support_face_in_reach_or_line_of_sight actualEye=({},{},{}) target=({},{},{})",
                        eyeX(mc.player), eyeY(mc.player), eyeZ(mc.player), target.x(), target.y(), target.z());
                throw new IllegalStateException("no_clear_face_after_standing_path:no_exposed_support_face_in_reach_or_line_of_sight");
            }
            atPosition = true;
            io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent build] standing at {} for target=({},{},{}) face={}",
                    mc.player.blockPosition().toShortString(), target.x(), target.y(), target.z(), candidate.face());
            return true;
        }
        if (plannedTarget == null || !plannedTarget.equals(target)) {
            plannedTarget = target; atPosition = false; candidate = null; pendingPlacement = false;
            targetX = target.x(); targetY = target.y(); targetZ = target.z(); targetBlockId = target.blockId();
            BlockPos here = mc.player.blockPosition();
            if (isSafeStanding(mc, here, target)) {
                candidate = solveFlexible(mc, target, eyeX(mc.player), eyeY(mc.player), eyeZ(mc.player));
                if (candidate != null) {
                    atPosition = true;
                    io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent build] current stand {} already reaches target=({},{},{}) face={}",
                            here.toShortString(), target.x(), target.y(), target.z(), candidate.face());
                    return true;
                }
            }
            List<BlockPos> spots = viableStandingPositions(mc, target).stream().filter(b -> !planTargetCells.contains(b)).toList();
            if (spots.isEmpty()) {
                io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent build] no viable stand target=({},{},{}) player={} onGround={} eye=({},{},{}) belowSolid={}",
                        target.x(), target.y(), target.z(), mc.player.blockPosition().toShortString(), mc.player.onGround(),
                        eyeX(mc.player), eyeY(mc.player), eyeZ(mc.player), mc.level.getBlockState(mc.player.blockPosition().below()).isSolid());
                throw new IllegalStateException("no_viable_standing_position_for_target");
            }
            plannedStands = spots;
            // Tight horizontal arrival: placement rays were pre-validated from the stand centre; a loose 0.25 tolerance
            // can stop far enough sideways that the actual clip hits a different block/face or misses.
            path = PathExecutor.walkTo(owner, Goal.oneOf(spots)).sprint(false).arriveTolerance(0.1);
            io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent build] planning stand for target=({},{},{}) block={} candidateStands={}",
                    target.x(), target.y(), target.z(), target.blockId(), spots.size());
            return false;
        }
        return atPosition && candidate != null;
    }
    /** Prefer a higher stand that ground walking could not reach; otherwise use any pre-validated stand. */
    private static BlockPos chooseFlightStand(Minecraft mc, List<BlockPos> spots) {
        BlockPos here = mc.player.blockPosition();
        for (BlockPos b : spots) if (b.getY() > here.getY()) return b;
        return spots.isEmpty() ? null : spots.get(0);
    }

    @Override public boolean prepareBlock(int ordinal, BuildPlanner.Target target) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || target == null) return false;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (stack.isEmpty()) continue;
            String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            if (!BridgeInventoryPolicy.isKnownSafe(id) || !target.blockId().equals(id)) continue;
            selectedSlot = slot; countBefore = stack.getCount(); targetBlockId = target.blockId();
            InputManager.selectHotbar(slot);
            return true;
        }
        return false;
    }

    @Override public BridgeGeometry.Placement placementFor(int ordinal, BuildPlanner.Target target) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || target == null) return null;
        if (candidate == null) candidate = solveFlexible(mc, target, eyeX(mc.player), eyeY(mc.player), eyeZ(mc.player));
        if (candidate == null) return null;
        targetX = target.x(); targetY = target.y(); targetZ = target.z(); targetBlockId = target.blockId();
        return new BridgeGeometry.Placement(candidate.supportX(), candidate.supportY(), candidate.supportZ(),
                candidate.hitX(), candidate.hitY(), candidate.hitZ(), 0f, 0f,
                target.x() + 0.5, target.y(), target.z() + 0.5);
    }

    @Override public void aimAt(int ordinal, BridgeGeometry.Placement placement) {
        if (candidate == null) return;
        RotationManager.lookAt(owner, aimPoint(candidate), RotationManager.PRIORITY_AIM, 25.0f);
    }
    /** Aim a few centimetres outside the clicked face along its normal so the crosshair ray approaches that face,
     * not an adjacent side face when a smoothing tolerance lands slightly off the face-centre plane. */
    private static Vec3 aimPoint(BridgePlacementSolver.Candidate c) {
        var f = c.face();
        return new Vec3(c.hitX() + f.dx * 0.04, c.hitY() + f.dy * 0.04, c.hitZ() + f.dz * 0.04);
    }

    @Override public void requestPlace(int ordinal) {
        pendingPlacement = selectedSlot >= 0 && candidate != null;
    }

    @Override public boolean blockPresent(int ordinal, BuildPlanner.Target target, BridgeGeometry.Placement placement) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || candidate == null) return false;
        if (pendingPlacement) {
            if (!RotationManager.isOnTarget(2.0f)) return false;
            Direction dir = Direction.valueOf(candidate.face().name());
            BlockPos supportPos = new BlockPos(candidate.supportX(), candidate.supportY(), candidate.supportZ());
            // Unlike a blind packet, require the actual crosshair hit result to be on the solved exposed face
            // (occlusion/black-box gives MISS or another block) and within survival reach before clicking.
            if (!(mc.hitResult instanceof BlockHitResult live) || !live.getBlockPos().equals(supportPos) || live.getDirection() != dir) {
                RotationManager.lookAt(owner, aimPoint(candidate), RotationManager.PRIORITY_AIM, 25.0f);
                return false;
            }
            if (mc.player.getEyePosition().distanceToSqr(live.getLocation()) > 4.5 * 4.5) return false;
            pendingPlacement = false;
            InputManager.selectHotbar(selectedSlot);
            var result = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, live);
            // We call the game-mode action directly rather than Minecraft.startUseItem, so reproduce vanilla's
            // first-person arm swing / ServerboundSwingPacket when the action consumes input.
            HandSwing.afterUse(mc.player, result);
        }
        var state = mc.level.getBlockState(new BlockPos(targetX, targetY, targetZ));
        boolean present = !state.isAir();
        String actual = present ? BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString() : "";
        if (present) {
            ItemStack stack = mc.player.getInventory().getItem(selectedSlot);
            int after = stack.isEmpty() ? 0 : stack.getCount();
            boolean exact = actual.equals(targetBlockId) && countBefore >= 0 && after < countBefore;
            io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent build] target-present target=({},{},{}) expected={} actual={} slot={} countBefore={} countAfter={} verified={}",
                    targetX, targetY, targetZ, targetBlockId, actual, selectedSlot, countBefore, after, exact);
            if (exact) { atPosition = false; candidate = null; plannedTarget = null; pendingPlacement = false; }
            return exact;
        }
        return false;
    }

    /** General building stays on its current safe stand; next target performs its own navigation. */
    @Override public boolean advanceWithoutStepping(int ordinal, BuildPlanner.Target target, BridgeGeometry.Placement placement) { return true; }
    @Override public void requestStep(int ordinal, BridgeGeometry.Placement placement) { }
    @Override public boolean standingOn(int ordinal, BridgeGeometry.Placement placement) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.onGround();
    }

    @Override public void releaseAll(String reason) {
        if (flyToStand != null) { flyToStand.cancel(reason); flyToStand = null; }
        if (path != null) { try { path.cancel(); } catch (RuntimeException ignored) { } path = null; }
        InputManager.releaseAll(owner);
        RotationManager.cancelAll(owner);
        pendingPlacement = false; atPosition = false; candidate = null; plannedTarget = null;
        plannedStands = List.of();
    }

    private static double eyeX(LocalPlayer p) { return p.getX(); }
    private static double eyeY(LocalPlayer p) { return p.getY() + 1.62; }
    private static double eyeZ(LocalPlayer p) { return p.getZ(); }

    private static List<BlockPos> viableStandingPositions(Minecraft mc, BuildPlanner.Target target) {
        List<BlockPos> out = new ArrayList<>();
        BlockPos here = mc.player.blockPosition(); double ex = eyeX(mc.player), ey = eyeY(mc.player), ez = eyeZ(mc.player);
        // Include ground stands several blocks below tall targets (a 5-high column is placed from the same floor);
        // the real reach/ray solver rejects candidates that cannot actually hit an exposed face.
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = -4; dy <= 2; dy++) {
            if (dx == 0 && dz == 0 && dy == 0) continue;
            BlockPos feet = new BlockPos(target.x() + dx, target.y() + dy, target.z() + dz);
            if (!isSafeStanding(mc, feet, target)) continue;
            double px = feet.getX() + 0.5, py = feet.getY() + 1.62, pz = feet.getZ() + 0.5;
            if (solveFace(mc, target, px, py, pz) == null) continue;
            out.add(feet);
        }
        out.sort(Comparator.comparingDouble(b -> b.distToCenterSqr(ex, ey, ez)));
        return out;
    }

    private static boolean isSafeStanding(Minecraft mc, BlockPos feet, BuildPlanner.Target target) {
        if (feet == null || feet.equals(new BlockPos(target.x(), target.y(), target.z()))) return false;
        var below = mc.level.getBlockState(feet.below());
        if (!below.isSolid() || !below.getFluidState().isEmpty()) return false;
        var at = mc.level.getBlockState(feet);
        var head = mc.level.getBlockState(feet.above());
        if (at.isSolid() || head.isSolid() || !at.getFluidState().isEmpty() || !head.getFluidState().isEmpty()) return false;
        AABB box = new AABB(feet.getX() + 0.05, feet.getY(), feet.getZ() + 0.05, feet.getX() + 0.95, feet.getY() + 1.8, feet.getZ() + 0.95);
        for (Entity e : mc.level.getEntitiesOfClass(Entity.class, box)) if (e != mc.player) return false;
        return true;
    }

    /** Real level support-face solve from one eye point; no candidate is accepted without actual clip == support face. */
    private static BridgePlacementSolver.Candidate solveFace(Minecraft mc, BuildPlanner.Target target, double ex, double ey, double ez) {
        BridgePlacementSolver.Result r = solveResult(mc, target, ex, ey, ez);
        return r.found() ? r.candidate() : null;
    }
    private static BridgePlacementSolver.Result solveResult(Minecraft mc, BuildPlanner.Target target, double ex, double ey, double ez) {
        int tx = target.x(), ty = target.y(), tz = target.z();
        BridgePlacementSolver.Probe probe = new BridgePlacementSolver.Probe() {
            public boolean solidSupport(int x, int y, int z) {
                var s = mc.level.getBlockState(new BlockPos(x, y, z)); return !s.isAir() && s.isSolid();
            }
            public boolean replaceableTarget(int x, int y, int z) { return mc.level.getBlockState(new BlockPos(x, y, z)).isAir(); }
            public boolean entityCollisionAtTarget(int x, int y, int z) {
                return !mc.level.getEntitiesOfClass(Entity.class, new AABB(x, y, z, x + 1, y + 1, z + 1)).isEmpty();
            }
            public boolean clearRay(double ox, double oy, double oz, double hx, double hy, double hz, BridgePlacementSolver.Face face) {
                var from = new Vec3(ox, oy, oz);
                var to = new Vec3(hx - face.dx * 0.02, hy - face.dy * 0.02, hz - face.dz * 0.02);
                HitResult hit = mc.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
                if (!(hit instanceof BlockHitResult b) || hit.getType() != HitResult.Type.BLOCK) return false;
                int sx = tx - face.dx, sy = ty - face.dy, sz = tz - face.dz;
                return b.getBlockPos().equals(new BlockPos(sx, sy, sz)) && b.getDirection() == Direction.valueOf(face.name());
            }
        };
        return BridgePlacementSolver.solve(ex, ey, ez, tx, ty, tz, 4.5, probe);
    }

    /**
     * Center-first exposed-face solve, then sample interior aim points on every exposed face. This handles a stand
     * arriving a few centimetres off the predicted centre where the exact face-centre ray hits another collider.
     */
    private static BridgePlacementSolver.Candidate solveFlexible(Minecraft mc, BuildPlanner.Target target, double ex, double ey, double ez) {
        BridgePlacementSolver.Result center = solveResult(mc, target, ex, ey, ez);
        if (center.found()) return center.candidate();
        int tx = target.x(), ty = target.y(), tz = target.z();
        if (!mc.level.getBlockState(new BlockPos(tx, ty, tz)).isAir()) return null;
        if (!mc.level.getEntitiesOfClass(Entity.class, new AABB(tx, ty, tz, tx + 1, ty + 1, tz + 1)).isEmpty()) return null;
        double[] ts = {0.5, 0.3, 0.7, 0.2, 0.8, 0.4, 0.6};
        BridgePlacementSolver.Candidate best = null;
        for (BridgePlacementSolver.Face face : BridgePlacementSolver.Face.values()) {
            int sx = tx - face.dx, sy = ty - face.dy, sz = tz - face.dz;
            var support = mc.level.getBlockState(new BlockPos(sx, sy, sz));
            if (support.isAir() || !support.isSolid()) continue;
            for (double a : ts) for (double b : ts) {
                double hx = sx + 0.5 + face.dx * 0.5, hy = sy + 0.5 + face.dy * 0.5, hz = sz + 0.5 + face.dz * 0.5;
                if (face.dx == 0 && face.dz == 0) { hx = sx + a; hz = sz + b; }
                else if (face.dx == 0) { hx = sx + a; hy = sy + b; }
                else { hz = sz + a; hy = sy + b; }
                double dx = hx - ex, dy = hy - ey, dz = hz - ez;
                double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (distance > 4.5 || (best != null && distance >= best.distance())) continue;
                var from = new Vec3(ex, ey, ez);
                var to = new Vec3(hx - face.dx * 0.02, hy - face.dy * 0.02, hz - face.dz * 0.02);
                HitResult hit = mc.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
                if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) continue;
                if (!blockHit.getBlockPos().equals(new BlockPos(sx, sy, sz)) || blockHit.getDirection() != Direction.valueOf(face.name())) continue;
                best = new BridgePlacementSolver.Candidate(face, sx, sy, sz, hx, hy, hz, distance);
            }
        }
        if (best != null) io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent build] flexible aim face={} support=({},{},{}) hit=({},{},{}) target=({},{},{})",
                best.face(), best.supportX(), best.supportY(), best.supportZ(), best.hitX(), best.hitY(), best.hitZ(), tx, ty, tz);
        return best;
    }
}
