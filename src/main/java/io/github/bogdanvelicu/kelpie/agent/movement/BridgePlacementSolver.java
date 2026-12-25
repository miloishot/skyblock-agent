package io.github.bogdanvelicu.kelpie.agent.movement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Baritone-style placement-face solver (pure): enumerate real adjacent support faces around the target block,
 * require replaceable target, no entity collision, reach from the player's eye and a clear ray to the face centre.
 * The game adapter must still confirm the actual client hit result/face before clicking.
 */
public final class BridgePlacementSolver {
    public enum Face {
        DOWN(0,-1,0), UP(0,1,0), NORTH(0,0,-1), SOUTH(0,0,1), WEST(-1,0,0), EAST(1,0,0);
        public final int dx, dy, dz;
        Face(int dx,int dy,int dz){this.dx=dx;this.dy=dy;this.dz=dz;}
    }
    public record Candidate(Face face, int supportX, int supportY, int supportZ, double hitX, double hitY, double hitZ, double distance) { }
    public record Result(boolean found, Candidate candidate, String reason) { }
    public interface Probe {
        boolean solidSupport(int x,int y,int z);
        boolean replaceableTarget(int x,int y,int z);
        boolean entityCollisionAtTarget(int x,int y,int z);
        boolean clearRay(double eyeX,double eyeY,double eyeZ,double hitX,double hitY,double hitZ,Face face);
    }
    private BridgePlacementSolver() { }
    public static Result solve(double eyeX,double eyeY,double eyeZ,int tx,int ty,int tz,double maxReach,Probe probe) {
        if (probe == null || !Double.isFinite(eyeX) || !Double.isFinite(eyeY) || !Double.isFinite(eyeZ)
                || !Double.isFinite(maxReach) || maxReach <= 0 || maxReach > 8) return new Result(false,null,"invalid_ray_or_reach");
        if (!probe.replaceableTarget(tx,ty,tz)) return new Result(false,null,"target_not_replaceable");
        if (probe.entityCollisionAtTarget(tx,ty,tz)) return new Result(false,null,"entity_collision_at_target");
        List<Candidate> candidates = new ArrayList<>();
        boolean anySupport = false;
        for (Face face : Face.values()) {
            int sx = tx - face.dx, sy = ty - face.dy, sz = tz - face.dz;
            if (!probe.solidSupport(sx,sy,sz)) continue;
            anySupport = true;
            double hx = sx + 0.5 + face.dx * 0.5, hy = sy + 0.5 + face.dy * 0.5, hz = sz + 0.5 + face.dz * 0.5;
            double dx = hx - eyeX, dy = hy - eyeY, dz = hz - eyeZ;
            double distance = Math.sqrt(dx*dx + dy*dy + dz*dz);
            if (distance > maxReach) continue;
            if (!probe.clearRay(eyeX,eyeY,eyeZ,hx,hy,hz,face)) continue;
            candidates.add(new Candidate(face, sx, sy, sz, hx, hy, hz, distance));
        }
        if (!anySupport) return new Result(false,null,"no_solid_support_around_target");
        if (candidates.isEmpty()) return new Result(false,null,"no_exposed_support_face_in_reach_or_line_of_sight");
        candidates.sort(Comparator.comparingDouble(Candidate::distance).thenComparingInt(c -> c.face().ordinal()));
        return new Result(true,candidates.get(0),"exposed_support_face_with_clear_ray");
    }
}
