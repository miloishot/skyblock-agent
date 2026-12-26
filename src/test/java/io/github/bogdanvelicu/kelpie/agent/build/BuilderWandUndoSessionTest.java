package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class BuilderWandUndoSessionTest {
    private static BuilderWandModel.Plan plan(int n) {
        return new BuilderWandModel.Plan(java.util.stream.IntStream.range(0,n).mapToObj(i->new BuilderWandModel.Target(i,0,0)).toList(), n, Math.min(n,3), Math.max(0,n-3), "connected_faces_extended");
    }
    @Test
    void onlyLatestUseCanBeUndoneOnceAndRestoresReportedRefunds() {
        BuilderWandUndoSession s=new BuilderWandUndoSession();
        s.record(plan(3),100,5000); s.record(plan(5),200,5000);
        var u=s.undo(1000); assertTrue(u.allowed()); assertEquals("latest_use_undone",u.reason());
        assertEquals(5,u.targets().size()); assertEquals(3,u.inventoryRefund()); assertEquals(2,u.storageRefund());
        assertEquals(List.of(4,3,2,1,0),u.targets().stream().map(BuilderWandModel.Target::x).toList());
        assertEquals("no_undo_offer",s.undo(1001).reason());
    }
    @Test
    void expiredUndoIsConsumedAndCannotBeRetriedAndNewUseReplacesOldOffer() {
        BuilderWandUndoSession s=new BuilderWandUndoSession();
        s.record(plan(2),100,500); assertFalse(s.hasOffer(601));
        var exp=s.undo(601); assertFalse(exp.allowed()); assertEquals("undo_expired",exp.reason()); assertEquals(0,exp.targets().size());
        assertEquals("no_undo_offer",s.undo(602).reason());
        s.record(plan(4),1000,500);
        assertTrue(s.hasOffer(1200)); assertFalse(s.hasOffer(1600));
        assertEquals(4,s.undo(1200).targets().size()); assertFalse(s.hasOffer(1200));
        s.record(plan(1),2000,500); assertEquals(1,s.undo(2100).targets().size());
        s.clear(); assertEquals("no_undo_offer",s.undo(2101).reason());
    }
    @Test
    void emptyPlanNonPositiveTtlAndNegativeClockDoNotCreateOffer() {
        BuilderWandUndoSession s=new BuilderWandUndoSession();
        s.record(plan(0),100,500); s.record(plan(3),100,0); s.record(plan(3),-1,500);
        assertEquals("no_undo_offer",s.undo(100).reason());
    }
}
