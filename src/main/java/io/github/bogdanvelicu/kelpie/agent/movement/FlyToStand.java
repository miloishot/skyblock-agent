package io.github.bogdanvelicu.kelpie.agent.movement;

import io.github.bogdanvelicu.kelpie.util.input.InputKey;
import io.github.bogdanvelicu.kelpie.util.input.InputManager;
import io.github.bogdanvelicu.kelpie.util.rotation.RotationManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Bounded free-flight movement to a standing block using only normal keyboard inputs. Requires the client's
 * server-granted abilities.mayfly to already be true; it never sets abilities, never teleports, and releases every key
 * on failure. Stages: double-tap JUMP takeoff -> ascend above the stand -> rotate/move FORWARD over it -> SNEAK down
 * until observed onGround -> verify target position. Flight mode may remain granted after landing; this controller
 * only owns the movement keys it pressed.
 */
public final class FlyToStand {
    public enum Status { RUNNING, DONE, FAILED }
    public enum Phase { TAKEOFF, ASCEND, HORIZONTAL, DESCEND, DONE, FAILED }
    public record Progress(Status status, Phase phase, String reason, double horizontalDistance, double feetY) { }
    private final Object owner;
    private final int targetX, targetY, targetZ;
    private final double hoverY;
    private Phase phase = Phase.TAKEOFF;
    private int ticks, takeoffTicks;
    private String failure = "";
    private double lastX, lastZ;
    private boolean haveLast;
    public FlyToStand(Object owner, BlockPos standFeet) {
        if (owner == null || standFeet == null) throw new IllegalArgumentException("owner and target stand required");
        this.owner = owner; this.targetX = standFeet.getX(); this.targetY = standFeet.getY(); this.targetZ = standFeet.getZ();
        Minecraft mc = Minecraft.getInstance();
        double startY = mc.player == null ? targetY : mc.player.getY();
        // Clear any blocks at the starting elevation (e.g. descending from atop a wall whose next layer rises to foot
        // level) by first rising above both the target hover height and the starting height.
        this.hoverY = Math.max(targetY + 0.45, startY + 1.5);
    }
    public static boolean mayFly(LocalPlayer player) {
        return player != null && player.getAbilities().mayfly;
    }
    public Progress tick() {
        if (phase == Phase.DONE || phase == Phase.FAILED) return snapshot(phase == Phase.DONE ? "arrived_on_stand" : failure);
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return fail("missing_player_or_level");
        if (!p.getAbilities().mayfly) return fail("flight_not_granted");
        try {
            switch (phase) {
                case TAKEOFF -> takeoff(p);
                case ASCEND -> ascend(p);
                case HORIZONTAL -> horizontal(p);
                case DESCEND -> descend(p);
                default -> { }
            }
        } catch (RuntimeException e) {
            return fail("input_exception_" + e.getClass().getSimpleName());
        }
        return snapshot(phase == Phase.DONE ? "arrived_on_stand" : phase == Phase.FAILED ? failure : "flying_to_stand");
    }
    private void takeoff(LocalPlayer p) {
        if (p.getAbilities().flying) {
            InputManager.set(owner, InputKey.JUMP, false);
            phase = Phase.ASCEND; ticks = 0; takeoffTicks = 0;
            log("airborne flight enabled by granted input; ascending");
            return;
        }
        if (takeoffTicks++ > 50) { fail("takeoff_timeout"); return; }
        // Two normal jump presses: first leaves the ground, second toggles flight because mayfly is already granted.
        // 2 ticks down / 2 up: the second press comes 4 ticks after the first, inside vanilla's 7-tick double-tap
        // window (a longer release made takeoff just hop repeatedly).
        boolean press = (takeoffTicks % 4) < 2;
        InputManager.set(owner, InputKey.SNEAK, false);
        InputManager.set(owner, InputKey.FORWARD, false);
        InputManager.set(owner, InputKey.JUMP, press);
    }
    private void ascend(LocalPlayer p) {
        if (!p.getAbilities().flying) { fail("flight_lost_during_ascend"); return; }
        if (p.getY() >= hoverY) {
            InputManager.set(owner, InputKey.JUMP, false);
            phase = Phase.HORIZONTAL; ticks = 0; haveLast = false;
            log("reached hover height; moving horizontally");
            return;
        }
        if (++ticks > 100) { fail("ascend_timeout"); return; }
        InputManager.set(owner, InputKey.SNEAK, false);
        InputManager.set(owner, InputKey.JUMP, true);
    }
    private void horizontal(LocalPlayer p) {
        if (!p.getAbilities().flying) { fail("flight_lost_during_horizontal"); return; }
        double dx = targetX + 0.5 - p.getX(), dz = targetZ + 0.5 - p.getZ();
        double distance = Math.hypot(dx, dz);
        if (!haveLast) { lastX = p.getX(); lastZ = p.getZ(); haveLast = true; }
        double horizontalSpeed = Math.hypot(p.getX() - lastX, p.getZ() - lastZ);
        lastX = p.getX(); lastZ = p.getZ();
        if (distance <= 0.22 && horizontalSpeed < 0.025) {
            InputManager.set(owner, InputKey.FORWARD, false);
            InputManager.set(owner, InputKey.JUMP, false);
            phase = Phase.DESCEND; ticks = 0;
            log("over target stand; descending");
            return;
        }
        if (++ticks > 260) { fail("horizontal_timeout_" + String.format(java.util.Locale.ROOT, "%.2f", distance)); return; }
        InputManager.set(owner, InputKey.JUMP, false);
        InputManager.set(owner, InputKey.SNEAK, false);
        RotationManager.lookAt(owner, new Vec3(targetX + 0.5, p.getY() + 1.62, targetZ + 0.5), RotationManager.PRIORITY_AIM, 20.0f);
        // Flying has low drag: a held key coasts well past the stand. Throttle short forward pulses to a low speed
        // and only enter DESCEND once both distance and observed per-tick speed are small.
        InputManager.set(owner, InputKey.FORWARD, distance > 0.38 && horizontalSpeed < 0.10);
    }
    private void descend(LocalPlayer p) {
        InputManager.set(owner, InputKey.FORWARD, false);
        InputManager.set(owner, InputKey.JUMP, false);
        if (p.onGround()) {
            InputManager.set(owner, InputKey.SNEAK, false);
            double dx = p.getX() - (targetX + 0.5), dz = p.getZ() - (targetZ + 0.5);
            if (Math.hypot(dx, dz) > 0.45 || Math.abs(p.getY() - targetY) > 0.25) {
                fail("landed_off_target"); return;
            }
            phase = Phase.DONE;
            log("landed on target stand; keys released");
            return;
        }
        if (p.getY() < targetY - 0.6) { fail("descended_below_target"); return; }
        if (++ticks > 100) { fail("descend_timeout"); return; }
        InputManager.set(owner, InputKey.SNEAK, true);
    }
    private Progress fail(String why) {
        failure = why; phase = Phase.FAILED;
        cancel("fly_failed:" + why);
        return snapshot(why);
    }
    /** Idempotent release of the keys this movement may own. Never changes abilities or position. */
    public void cancel(String reason) {
        InputManager.set(owner, InputKey.JUMP, false);
        InputManager.set(owner, InputKey.SNEAK, false);
        InputManager.set(owner, InputKey.FORWARD, false);
    }
    private Progress snapshot(String reason) {
        Minecraft mc = Minecraft.getInstance(); LocalPlayer p = mc.player;
        double distance = p == null ? Double.POSITIVE_INFINITY : Math.hypot(p.getX() - (targetX + 0.5), p.getZ() - (targetZ + 0.5));
        return new Progress(phase == Phase.DONE ? Status.DONE : phase == Phase.FAILED ? Status.FAILED : Status.RUNNING,
                phase, reason, distance, p == null ? Double.NaN : p.getY());
    }
    private void log(String message) {
        io.github.bogdanvelicu.kelpie.Kelpie.LOGGER.info("[SkyAgent flight] target=({},{},{}) phase={} {}", targetX, targetY, targetZ, phase, message);
    }
}
