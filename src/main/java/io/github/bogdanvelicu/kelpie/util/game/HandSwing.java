package io.github.bogdanvelicu.kelpie.util.game;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Compatibility shim for vanilla first-person swing after a direct GameMode use action. The swing method signature
 * differs between the supported MC snapshots; reflection keeps one source compiling on both.
 */
public final class HandSwing {
    private HandSwing() { }
    public static void afterUse(Player player, InteractionResult result) {
        if (player == null || result == null || !result.consumesAction()) return;
        try {
            Method legacy = null, modern = null;
            for (Method m : player.getClass().getMethods()) {
                if (!m.getName().equals("swing")) continue;
                Class<?>[] p = m.getParameterTypes();
                if (p.length == 1 && p[0] == InteractionHand.class) legacy = m;
                else if (p.length == 3 && p[0] == InteractionHand.class) modern = m;
            }
            if (modern != null) {
                Object animation = null;
                Class<?> type = modern.getParameterTypes()[1];
                for (Field f : type.getFields()) {
                    if (Modifier.isStatic(f.getModifiers()) && type.isAssignableFrom(f.getType()) && f.getName().equals("DEFAULT")) {
                        animation = f.get(null); break;
                    }
                }
                if (animation != null) { modern.invoke(player, InteractionHand.MAIN_HAND, animation, false); return; }
            }
            if (legacy != null) legacy.invoke(player, InteractionHand.MAIN_HAND);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Animation is cosmetic; never let a version signature mismatch break an already validated placement.
        }
    }
}
