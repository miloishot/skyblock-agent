package io.github.bogdanvelicu.kelpie.agent.scheduler;

import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class ScheduleGateControllerTest {
    private static final ZoneId SG=ZoneId.of("Asia/Singapore");
    private static final GatedScheduler.Window DAY=new GatedScheduler.Window(SG,LocalTime.of(9,0),LocalTime.of(22,0),false);
    private static long at(int day,int hour){return ZonedDateTime.of(2026,12,day,hour,0,0,0,SG).toInstant().toEpochMilli();}
    @Test
    void startsDisabledCommitCountersCapsAndSafetyLatchFailClosed(){
        ScheduleGateController c=new ScheduleGateController();
        assertEquals("user_not_enabled",c.evaluate(at(25,10),DAY,true,2,1.0,3.0,0.4).reason());
        assertFalse(c.commitRunStart(at(25,10),DAY,true,2,1.0,3.0,0.4)); assertEquals(0,c.runsToday());
        c.enable();
        assertTrue(c.commitRunStart(at(25,10),DAY,true,2,1.0,3.0,0.4)); assertEquals(1,c.runsToday()); assertEquals(0.4,c.spentTodayUsd(),1e-9);
        assertEquals("outside_window",c.evaluate(at(25,8),DAY,true,2,1.0,3.0,0.4).reason());
        assertTrue(c.commitRunStart(at(25,11),DAY,true,2,1.0,3.0,0.4)); assertEquals(2,c.runsToday()); assertEquals(0.8,c.spentTodayUsd(),1e-9);
        assertEquals("daily_run_cap",c.evaluate(at(25,12),DAY,true,2,1.0,3.0,0.4).reason());
        assertFalse(c.commitRunStart(at(25,12),DAY,true,2,1.0,3.0,0.4)); assertEquals(2,c.runsToday());
        c.disable(); c.enable(); assertEquals(2,c.runsToday()); c.latchSafety();
        assertEquals("user_not_enabled",c.evaluate(at(25,12),DAY,true,2,1.0,3.0,0.1).reason());
        c.enable(); assertEquals("safety_stop_latched",c.evaluate(at(25,12),DAY,true,2,1.0,3.0,0.1).reason());
    }
    @Test
    void dayRolloverResetsDailyButKeepsMonthlyAndMonthRolloverResetsBoth(){
        ScheduleGateController c=new ScheduleGateController(); c.enable();
        assertTrue(c.commitRunStart(at(25,10),DAY,true,1,0.5,2.0,0.3));
        assertTrue(c.evaluate(at(26,10),DAY,true,1,0.5,2.0,0.2).allowed());
        assertEquals(0,c.runsToday()); assertEquals(0.0,c.spentTodayUsd(),1e-9); assertEquals(0.3,c.spentMonthUsd(),1e-9);
        assertTrue(c.commitRunStart(at(26,10),DAY,true,1,0.5,2.0,0.2)); assertEquals(0.5,c.spentMonthUsd(),1e-9);
        long nextMonth=ZonedDateTime.of(2027,1,2,10,0,0,0,SG).toInstant().toEpochMilli();
        assertTrue(c.commitRunStart(nextMonth,DAY,true,1,0.5,2.0,0.3)); assertEquals(0.3,c.spentMonthUsd(),1e-9);
        assertFalse(c.commitRunStart(nextMonth,DAY,true,1,0.5,2.0,-1)); assertEquals(1,c.runsToday());
        assertFalse(c.evaluate(at(25,10),null,true,1,0.5,2.0,0.1).allowed());
    }
}
