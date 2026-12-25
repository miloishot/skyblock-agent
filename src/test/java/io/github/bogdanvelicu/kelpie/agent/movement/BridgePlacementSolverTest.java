package io.github.bogdanvelicu.kelpie.agent.movement;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BridgePlacementSolverTest {
    private static final class P implements BridgePlacementSolver.Probe {
        Set<String> solids = new HashSet<>();
        boolean replaceable = true, entity = false;
        Set<BridgePlacementSolver.Face> blockedRays = new HashSet<>();
        public boolean solidSupport(int x,int y,int z){return solids.contains(x+","+y+","+z);}
        public boolean replaceableTarget(int x,int y,int z){return replaceable;}
        public boolean entityCollisionAtTarget(int x,int y,int z){return entity;}
        public boolean clearRay(double ex,double ey,double ez,double hx,double hy,double hz,BridgePlacementSolver.Face f){return !blockedRays.contains(f);}
    }
    private static final double EX=7.5, EY=101.62, EZ=15.5;

    @Test
    void choosesExposedSupportFaceWithExactHitCentreAndDistance() {
        P p = new P(); p.solids.add("7,99,15");
        BridgePlacementSolver.Result r = BridgePlacementSolver.solve(EX,EY,EZ,7,99,16,4.5,p);
        assertTrue(r.found());
        BridgePlacementSolver.Candidate c = r.candidate();
        assertEquals(BridgePlacementSolver.Face.SOUTH,c.face());
        assertEquals(7,c.supportX()); assertEquals(99,c.supportY()); assertEquals(15,c.supportZ());
        assertEquals(7.5,c.hitX(),1e-9); assertEquals(99.5,c.hitY(),1e-9); assertEquals(16.0,c.hitZ(),1e-9);
        assertTrue(c.distance() > 2.1 && c.distance() < 3.0);
    }
    @Test
    void fallsBackToAnotherSupportFaceWhenNearestSideRayIsBlockedAndRejectsBadTargets() {
        P p = new P(); p.solids.add("7,99,15"); p.solids.add("7,98,16");
        p.blockedRays.add(BridgePlacementSolver.Face.SOUTH);
        BridgePlacementSolver.Result fallback = BridgePlacementSolver.solve(EX,EY,EZ,7,99,16,4.5,p);
        assertTrue(fallback.found()); assertEquals(BridgePlacementSolver.Face.UP,fallback.candidate().face());
        P solidTarget = new P(); solidTarget.solids.add("7,99,15"); solidTarget.replaceable=false;
        assertEquals("target_not_replaceable",BridgePlacementSolver.solve(EX,EY,EZ,7,99,16,4.5,solidTarget).reason());
        P entity = new P(); entity.solids.add("7,99,15"); entity.entity=true;
        assertEquals("entity_collision_at_target",BridgePlacementSolver.solve(EX,EY,EZ,7,99,16,4.5,entity).reason());
    }
    @Test
    void noSupportOutOfReachAllRaysBlockedAndInvalidInputFailClosed() {
        P none = new P();
        assertEquals("no_solid_support_around_target",BridgePlacementSolver.solve(EX,EY,EZ,7,99,16,4.5,none).reason());
        P p = new P(); p.solids.add("7,99,15");
        assertEquals("no_exposed_support_face_in_reach_or_line_of_sight",BridgePlacementSolver.solve(EX,EY,EZ,7,99,16,1.0,p).reason());
        p.blockedRays.add(BridgePlacementSolver.Face.SOUTH);
        assertEquals("no_exposed_support_face_in_reach_or_line_of_sight",BridgePlacementSolver.solve(EX,EY,EZ,7,99,16,4.5,p).reason());
        assertEquals("invalid_ray_or_reach",BridgePlacementSolver.solve(Double.NaN,EY,EZ,7,99,16,4.5,p).reason());
        assertEquals("invalid_ray_or_reach",BridgePlacementSolver.solve(EX,EY,EZ,7,99,16,9,p).reason());
        assertEquals("invalid_ray_or_reach",BridgePlacementSolver.solve(EX,EY,EZ,7,99,16,4.5,null).reason());
    }
}
