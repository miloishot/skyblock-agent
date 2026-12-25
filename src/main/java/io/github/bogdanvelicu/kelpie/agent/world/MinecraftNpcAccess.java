package io.github.bogdanvelicu.kelpie.agent.world;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Real local entity interaction adapter: locate a nearby observed entity and send one vanilla main-hand interact packet. */
public final class MinecraftNpcAccess {
    private MinecraftNpcAccess() { }
    public static int interactNearest(Minecraft mc, Vec3 target, double radius) {
        if (mc == null || mc.player == null || mc.level == null || target == null || !Double.isFinite(radius) || radius <= 0 || radius > 6) return -1;
        Entity best = null; double bestD = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player) continue;
            double d = e.position().distanceToSqr(target);
            if (d <= radius * radius && d < bestD) { best = e; bestD = d; }
        }
        if (best == null) return -1;
        mc.player.connection.send(new ServerboundInteractPacket(best.getId(), InteractionHand.MAIN_HAND, new Vec3(0, 1, 0), false));
        return best.getId();
    }
}
