package io.github.bogdanvelicu.kelpie.agent.build;

import io.github.bogdanvelicu.kelpie.util.render.Render3D;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Fabric world-overlay adapter for BuildDebugModel ghosts: real 3D boxes + next-target ray; ghosts are debug only. */
public final class BuildDebugRenderer {
    private static volatile BuildDebugModel.Snapshot current;
    private static volatile FlightTarget flightTarget;
    public record FlightTarget(int x, int y, int z, int argb, String label) { }
    private BuildDebugRenderer() { }
    public static void publish(BuildDebugModel.Snapshot snapshot) { current = snapshot; }
    public static void clear() { current = null; }
    public static BuildDebugModel.Snapshot current() { return current; }
    /** Shows the stand the flight controller is heading for; debug-only world box, never a real block. */
    public static void publishFlightTarget(BlockPos feet, String label) {
        if (feet != null) flightTarget = new FlightTarget(feet.getX(), feet.getY(), feet.getZ(), 0xFF33DDFF, label == null ? "flight target" : label);
    }
    public static void clearFlightTarget() { flightTarget = null; }
    public static FlightTarget flightTarget() { return flightTarget; }
    public static void tick() {
        BuildDebugModel.Snapshot s = current;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        Vec3 eye = mc.player.getEyePosition();
        FlightTarget ft = flightTarget;
        if (ft != null) {
            BlockPos pos = new BlockPos(ft.x(), ft.y(), ft.z());
            Render3D.blockBox(pos, ft.argb(), 0x4422DDFF, true);
            Vec3 centre = new Vec3(ft.x() + 0.5, ft.y() + 0.5, ft.z() + 0.5);
            Render3D.line(eye, centre, ft.argb(), 2.5f, true);
            Render3D.text("FLY TO " + ft.x() + "," + ft.y() + "," + ft.z(), new Vec3(ft.x() + 0.5, ft.y() + 1.1, ft.z() + 0.5), ft.argb(), 0.4f, true);
        }
        if (s == null || s.ghosts().isEmpty()) return;
        for (BuildDebugModel.Ghost g : s.ghosts()) {
            BlockPos pos = new BlockPos(g.x(), g.y(), g.z());
            int fill = 0x33000000 | (g.argb() & 0x00FFFFFF);
            Render3D.blockBox(pos, g.argb(), fill, true);
            if (g.state() == BuildDebugModel.GhostState.NEXT || g.state() == BuildDebugModel.GhostState.VALID_TARGET) {
                Render3D.line(eye, new Vec3(g.x() + 0.5, g.y() + 0.5, g.z() + 0.5), g.argb(), 2.0f, true);
                Render3D.text(g.state() == BuildDebugModel.GhostState.NEXT ? "next build" : "valid target",
                        new Vec3(g.x() + 0.5, g.y() + 1.15, g.z() + 0.5), g.argb(), 1.0f, true);
            }
        }
    }
}
