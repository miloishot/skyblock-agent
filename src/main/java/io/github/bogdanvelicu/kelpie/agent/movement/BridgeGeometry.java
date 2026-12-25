package io.github.bogdanvelicu.kelpie.agent.movement;

/** Pure aiming/stepping geometry for one straight bridge block; real adapter still performs input and verification. */
public final class BridgeGeometry {
    public record Placement(int supportX, int supportY, int supportZ, double aimX, double aimY, double aimZ,
                            float yawDegrees, float pitchDegrees, double stepX, double stepY, double stepZ) { }

    private BridgeGeometry() { }

    /**
     * Player stands on block center column at (currentX,currentY,currentZ), where currentY is the feet/support-top level.
     * The next support block belongs at y-1 one cardinal step away; aim at the exposed side face of the current support
     * block (not below the void). Step destination is the next block's center column.
     */
    public static Placement next(int currentX, int currentY, int currentZ, int stepX, int stepZ, double eyeHeight) {
        if (Math.abs(stepX) + Math.abs(stepZ) != 1) throw new IllegalArgumentException("bridge step must be cardinal unit");
        if (!Double.isFinite(eyeHeight) || eyeHeight <= 0 || eyeHeight > 3.0) throw new IllegalArgumentException("eyeHeight invalid");
        int supportY = currentY - 1;
        double aimX = currentX + 0.5 + stepX * 0.5;
        double aimY = supportY + 0.5;
        double aimZ = currentZ + 0.5 + stepZ * 0.5;
        double eyeX = currentX + 0.5, eyeY = currentY + eyeHeight, eyeZ = currentZ + 0.5;
        double dx = aimX - eyeX, dy = aimY - eyeY, dz = aimZ - eyeZ;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        pitch = Math.max(-90f, Math.min(90f, pitch));
        return new Placement(currentX + stepX, supportY, currentZ + stepZ, aimX, aimY, aimZ, yaw, pitch,
                currentX + stepX + 0.5, currentY, currentZ + stepZ + 0.5);
    }
}
