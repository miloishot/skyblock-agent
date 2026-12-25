package io.github.bogdanvelicu.kelpie.agent.scheduler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.time.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class GatedRoutineSchedulerTest {
    private static final ZoneId SG=ZoneId.of("Asia/Singapore");
    private static final GatedScheduler.Window DAY=new GatedScheduler.Window(SG,LocalTime.of(9,0),LocalTime.of(22,0),false);
    private static long at(int hour){return ZonedDateTime.of(2026,12,25,hour,0,0,0,SG).toInstant().toEpochMilli();}
    private static GatedRoutineScheduler.Plan plan(){return new GatedRoutineScheduler.Plan("local_tree_harvest","gap_walk_local_tree_4_100_10",DAY,600,2,1.0,3.0,0.25);}
    @Test
    void neverStartsUntilArmedThenStartsOnceAndDisarmsTerminal(@TempDir Path dir){
        ScheduleGateService gate=new ScheduleGateService(dir.resolve("g.json")); gate.enable();
        GatedRoutineScheduler s=new GatedRoutineScheduler(); AtomicInteger starts=new AtomicInteger();
        GatedRoutineScheduler.Starter starter=(id,g,b)->{assertEquals("local_tree_harvest",id);assertTrue(g.startsWith("gap_walk"));assertEquals(600,b);starts.incrementAndGet();return true;};
        assertEquals("scheduler_not_armed",s.tick(at(10),true,gate,starter).reason()); assertEquals(0,starts.get());
        assertFalse(s.arm(null)); assertTrue(s.arm(plan())); assertFalse(s.arm(plan())); assertTrue(s.isArmed());
        assertEquals("user_not_enabled",s.tick(at(10),true,new ScheduleGateService(dir.resolve("off.json")),starter).reason());
        assertEquals(0,starts.get()); assertTrue(s.isArmed());
        assertEquals("outside_window",s.tick(at(8),true,gate,starter).reason()); assertTrue(s.isArmed()); assertEquals(0,starts.get());
        GatedScheduler.Decision ok=s.tick(at(10),true,gate,starter); assertTrue(ok.allowed()); assertEquals("gate_committed_and_routine_started",ok.reason());
        assertEquals(1,starts.get()); assertFalse(s.isArmed()); assertEquals(1,gate.runsToday());
        assertEquals("scheduler_not_armed",s.tick(at(11),true,gate,starter).reason()); assertEquals(1,starts.get()); assertEquals(1,gate.runsToday());
    }
    @Test
    void safetyAndStarterRejectionDoNotRetryOrDoubleLaunch(@TempDir Path dir){
        ScheduleGateService gate=new ScheduleGateService(dir.resolve("g.json")); gate.enable(); gate.latchSafety(); gate.enable();
        GatedRoutineScheduler s=new GatedRoutineScheduler(); assertTrue(s.arm(plan())); AtomicInteger starts=new AtomicInteger();
        assertEquals("safety_stop_latched",s.tick(at(10),true,gate,(a,b,c)->{starts.incrementAndGet();return true;}).reason()); assertTrue(s.isArmed());
        ScheduleGateService gate2=new ScheduleGateService(dir.resolve("g2.json")); gate2.enable(); s.disarm(); assertTrue(s.arm(plan()));
        GatedScheduler.Decision d=s.tick(at(10),true,gate2,(a,b,c)->{starts.incrementAndGet();return false;});
        assertFalse(d.allowed()); assertEquals("starter_rejected_after_gate_commit_run_counted_never_retried",d.reason()); assertEquals(1,starts.get());
        assertFalse(s.isArmed()); assertEquals(1,gate2.runsToday());
        assertTrue(s.tick(at(11),true,gate2,(a,b,c)->{starts.incrementAndGet();return true;}).reason().contains("not_armed")); assertEquals(1,starts.get());
    }
}
