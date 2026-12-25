package io.github.bogdanvelicu.kelpie.agent.build;

import io.github.bogdanvelicu.kelpie.util.render.Render3D;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Fabric world-overlay adapter for BuildDebugModel ghosts: real 3D boxes + next-target ray; ghosts are debug only. */
public final class BuildDebugRenderer {
    private static volatile BuildDebugModel.Snapshot current;
    private BuildDebugRenderer() { }
    public static void publish(BuildDebugModel.Snapshot snapshot) { current = snapshot; }
    public static void clear() { current = null; }
    public static BuildDebugModel.Snapshot current() { return current; }
    public static void tick() {
        BuildDebugModel.Snapshot s = current;
        Minecraft mc = Minecraft.getInstance();
        if (s == null || s.ghosts().isEmpty() || mc.player == null || mc.level == null) return;
        Vec3 eye = mc.player.getEyePosition();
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
