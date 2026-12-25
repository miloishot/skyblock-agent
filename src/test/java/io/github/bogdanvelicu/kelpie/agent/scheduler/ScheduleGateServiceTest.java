package io.github.bogdanvelicu.kelpie.agent.scheduler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class ScheduleGateServiceTest {
    private static final ZoneId SG=ZoneId.of("Asia/Singapore");
    private static final GatedScheduler.Window DAY=new GatedScheduler.Window(SG,LocalTime.of(9,0),LocalTime.of(22,0),false);
    private static long at=ZonedDateTime.of(2026,12,25,10,0,0,0,SG).toInstant().toEpochMilli();
    @Test
    void committedRunAndSafetyLatchSurviveReloadButRequireExplicitEnableAgain(@TempDir Path dir){
        Path f=dir.resolve("schedule.json"); ScheduleGateService a=new ScheduleGateService(f);
        assertFalse(a.commitRunStart(at,DAY,true,3,2.0,5.0,0.25)); assertFalse(Files.exists(f));
        a.enable(); assertTrue(a.commitRunStart(at,DAY,true,3,2.0,5.0,0.25)); assertTrue(Files.exists(f)); assertEquals(1,a.runsToday());
        a.disable(); ScheduleGateService b=new ScheduleGateService(f);
        assertFalse(b.isEnabled()); assertEquals(1,b.runsToday()); assertFalse(b.commitRunStart(at,DAY,true,3,2.0,5.0,0.25));
        b.enable(); b.latchSafety(); ScheduleGateService c=new ScheduleGateService(f); c.enable();
        assertTrue(c.isSafetyLatched()); assertEquals("safety_stop_latched",c.evaluate(at,DAY,true,3,2.0,5.0,0.25).reason());
        assertEquals(1,c.runsToday());
    }
}
