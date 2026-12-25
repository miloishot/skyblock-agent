package io.github.bogdanvelicu.kelpie.agent.scheduler;

import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class GatedSchedulerTest {
    private static final ZoneId SG = ZoneId.of("Asia/Singapore");
    private static final GatedScheduler.Window DAY = new GatedScheduler.Window(SG, LocalTime.of(9,0), LocalTime.of(22,0), false);
    private static final GatedScheduler.Window NIGHT = new GatedScheduler.Window(SG, LocalTime.of(22,0), LocalTime.of(6,0), true);
    private static long epoch(int h,int m){ return ZonedDateTime.of(2026,12,25,h,m,0,0,SG).toInstant().toEpochMilli(); }
    private static GatedScheduler.Request req(long at,boolean user,boolean safety,boolean privateGarden,int runs,double spentDay,double spentMonth){return new GatedScheduler.Request(at,user,DAY,safety,privateGarden,runs,5,spentDay,2.0,spentMonth,5.0,0.25);}
    @Test
    void requiresExplicitUserEnableWindowPrivateContextNoSafetyStopAndCaps() {
        assertEquals("all_gates_passed_manual_start_still_required",GatedScheduler.evaluate(req(epoch(10,0),true,false,true,0,0.0,0.0)).reason());
        assertEquals("user_not_enabled",GatedScheduler.evaluate(req(epoch(10,0),false,false,true,0,0.0,0.0)).reason());
        assertEquals("outside_window",GatedScheduler.evaluate(req(epoch(8,59),true,false,true,0,0.0,0.0)).reason());
        assertEquals("outside_window",GatedScheduler.evaluate(req(epoch(22,0),true,false,true,0,0.0,0.0)).reason());
        assertEquals("safety_stop_latched",GatedScheduler.evaluate(req(epoch(10,0),true,true,true,0,0.0,0.0)).reason());
        assertEquals("not_private_or_garden",GatedScheduler.evaluate(req(epoch(10,0),true,false,false,0,0.0,0.0)).reason());
        assertEquals("daily_run_cap",GatedScheduler.evaluate(req(epoch(10,0),true,false,true,5,0.0,0.0)).reason());
        assertEquals("daily_budget_cap",GatedScheduler.evaluate(req(epoch(10,0),true,false,true,0,1.9,0.0)).reason());
        assertEquals("monthly_budget_cap",GatedScheduler.evaluate(req(epoch(10,0),true,false,true,0,0.0,4.9)).reason());
        assertFalse(GatedScheduler.evaluate(null).allowed());
    }
    @Test
    void overnightWindowCrossesMidnightAndEndExclusiveBoundaryIsClosed() {
        assertTrue(NIGHT.contains(ZonedDateTime.of(2026,12,25,23,0,0,0,SG)));
        assertTrue(NIGHT.contains(ZonedDateTime.of(2026,12,26,5,59,0,0,SG)));
        assertFalse(NIGHT.contains(ZonedDateTime.of(2026,12,26,6,0,0,0,SG)));
        assertFalse(NIGHT.contains(ZonedDateTime.of(2026,12,25,12,0,0,0,SG)));
        GatedScheduler.Request night = new GatedScheduler.Request(epoch(23,0),true,NIGHT,false,true,0,5,0.0,2.0,0.0,5.0,0.0);
        assertTrue(GatedScheduler.evaluate(night).allowed());
        assertThrows(IllegalArgumentException.class,()->new GatedScheduler.Window(SG,LocalTime.NOON,LocalTime.NOON,false));
    }
}
