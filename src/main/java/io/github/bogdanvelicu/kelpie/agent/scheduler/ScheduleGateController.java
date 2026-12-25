package io.github.bogdanvelicu.kelpie.agent.scheduler;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZonedDateTime;

/**
 * Stateful in-memory schedule gate/counters. Starts disabled, never starts a timer/run itself. A caller must evaluate
 * then explicitly commit a run start; caps and spend only change on commit. Day/month rollover resets the right scope.
 */
public final class ScheduleGateController {
    private boolean enabled, safetyStop;
    private LocalDate day;
    private YearMonth month;
    private int runsToday;
    private double spentTodayUsd, spentMonthUsd;

    public synchronized void enable() { enabled = true; }
    public synchronized void disable() { enabled = false; }
    public synchronized void latchSafety() { safetyStop = true; enabled = false; }
    public synchronized boolean isEnabled() { return enabled; }
    public synchronized boolean isSafetyLatched() { return safetyStop; }
    public synchronized int runsToday() { return runsToday; }
    public synchronized double spentTodayUsd() { return spentTodayUsd; }
    public synchronized double spentMonthUsd() { return spentMonthUsd; }

    public synchronized GatedScheduler.Decision evaluate(long epochMs, GatedScheduler.Window window, boolean privateOrGarden,
            int maxRunsPerDay, double dailyCapUsd, double monthlyCapUsd, double estimatedRunCostUsd) {
        if (window == null) return new GatedScheduler.Decision(false, "missing_schedule_window");
        rollover(epochMs, window.zone());
        return GatedScheduler.evaluate(new GatedScheduler.Request(epochMs, enabled, window, safetyStop, privateOrGarden,
                runsToday, maxRunsPerDay, spentTodayUsd, dailyCapUsd, spentMonthUsd, monthlyCapUsd, estimatedRunCostUsd));
    }

    /** Explicit commit only after evaluate allowed; returns false and changes nothing on any denial. */
    public synchronized boolean commitRunStart(long epochMs, GatedScheduler.Window window, boolean privateOrGarden,
            int maxRunsPerDay, double dailyCapUsd, double monthlyCapUsd, double estimatedRunCostUsd) {
        GatedScheduler.Decision d = evaluate(epochMs, window, privateOrGarden, maxRunsPerDay, dailyCapUsd, monthlyCapUsd, estimatedRunCostUsd);
        if (!d.allowed()) return false;
        runsToday++;
        spentTodayUsd += estimatedRunCostUsd;
        spentMonthUsd += estimatedRunCostUsd;
        return true;
    }
    private void rollover(long epochMs, java.time.ZoneId zone) {
        ZonedDateTime at = Instant.ofEpochMilli(epochMs).atZone(zone);
        LocalDate d = at.toLocalDate(); YearMonth m = YearMonth.from(at);
        if (month == null || !month.equals(m)) { month = m; spentMonthUsd = 0; }
        if (day == null || !day.equals(d)) { day = d; runsToday = 0; spentTodayUsd = 0; }
    }
}
