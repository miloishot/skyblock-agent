package io.github.bogdanvelicu.kelpie.agent.scheduler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class ScheduleGateStoreTest {
    private static final ZoneId SG=ZoneId.of("Asia/Singapore");
    private static final GatedScheduler.Window DAY=new GatedScheduler.Window(SG,LocalTime.of(9,0),LocalTime.of(22,0),false);
    @Test
    void roundTripsCountersAndLatchButRestoreIsAlwaysDisabled(@TempDir Path dir){
        ScheduleGateController c=new ScheduleGateController(); c.enable();
        assertTrue(c.commitRunStart(ZonedDateTime.of(2026,12,25,10,0,0,0,SG).toInstant().toEpochMilli(),DAY,true,5,2.0,5.0,0.3));
        c.latchSafety(); Path f=dir.resolve("nested/schedule.json"); ScheduleGateStore store=new ScheduleGateStore(f);
        assertTrue(store.save(c)); assertTrue(Files.isRegularFile(f));
        ScheduleGateController r=store.load();
        assertFalse(r.isEnabled()); assertTrue(r.isSafetyLatched()); assertEquals(1,r.runsToday()); assertEquals(0.3,r.spentTodayUsd(),1e-9); assertEquals(0.3,r.spentMonthUsd(),1e-9);
        assertFalse(store.save(null));
    }
    @Test
    void missingCorruptOrInvalidPersistedDataFailsClosed(@TempDir Path dir)throws Exception{
        ScheduleGateStore missing=new ScheduleGateStore(dir.resolve("nope.json")); ScheduleGateController a=missing.load();
        assertFalse(a.isEnabled()); assertEquals(0,a.runsToday());
        Path bad=dir.resolve("bad.json"); Files.writeString(bad,"not json"); ScheduleGateController b=new ScheduleGateStore(bad).load(); assertFalse(b.isEnabled()); assertEquals(0,b.runsToday());
        ScheduleGateController c=ScheduleGateController.restoreDisabled(new ScheduleGateController.Snapshot(false,null,null,-1,1,1)); assertFalse(c.isEnabled()); assertEquals(0,c.runsToday());
        assertFalse(new ScheduleGateStore(null).save(new ScheduleGateController()));
    }
}
