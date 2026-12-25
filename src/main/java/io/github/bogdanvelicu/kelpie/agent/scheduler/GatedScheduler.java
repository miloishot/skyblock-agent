package io.github.bogdanvelicu.kelpie.agent.scheduler;

import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Pure gate for user-enabled scheduled sessions. Defaults deny: explicit user enable, active time window, private/
 * Garden context, no safety stop, daily/monthly spend and run caps must all pass. No auto-start or tick wiring here.
 */
public final class GatedScheduler {
    public record Window(ZoneId zone, LocalTime startInclusive, LocalTime endExclusive, boolean overnight) {
        public Window {
            if (zone == null || startInclusive == null || endExclusive == null || startInclusive.equals(endExclusive))
                throw new IllegalArgumentException("valid zone and distinct start/end required");
        }
        public boolean contains(ZonedDateTime at) {
            LocalTime t = at.withZoneSameInstant(zone).toLocalTime();
            if (!overnight) return !t.isBefore(startInclusive) && t.isBefore(endExclusive);
            return !t.isBefore(startInclusive) || t.isBefore(endExclusive);
        }
    }
    public record Request(long epochMs, boolean userEnabled, Window window, boolean safetyStop, boolean privateOrGarden,
                          int runsToday, int maxRunsPerDay, double spentTodayUsd, double dailyCapUsd,
                          double monthlySpentUsd, double monthlyCapUsd, double estimatedRunCostUsd) { }
    public record Decision(boolean allowed, String reason) { }
    private GatedScheduler() { }
    public static Decision evaluate(Request r) {
        if (r == null || r.window() == null) return new Decision(false, "missing_schedule_request");
        if (!r.userEnabled()) return new Decision(false, "user_not_enabled");
        if (r.safetyStop()) return new Decision(false, "safety_stop_latched");
        if (!r.privateOrGarden()) return new Decision(false, "not_private_or_garden");
        ZonedDateTime at = java.time.Instant.ofEpochMilli(r.epochMs()).atZone(r.window().zone());
        if (!r.window().contains(at)) return new Decision(false, "outside_window");
        if (r.runsToday() >= r.maxRunsPerDay()) return new Decision(false, "daily_run_cap");
        if (!Double.isFinite(r.estimatedRunCostUsd()) || r.estimatedRunCostUsd() < 0) return new Decision(false, "invalid_cost_estimate");
        if (Math.max(0, r.spentTodayUsd()) + r.estimatedRunCostUsd() > r.dailyCapUsd() + 1e-9) return new Decision(false, "daily_budget_cap");
        if (Math.max(0, r.monthlySpentUsd()) + r.estimatedRunCostUsd() > r.monthlyCapUsd() + 1e-9) return new Decision(false, "monthly_budget_cap");
        return new Decision(true, "all_gates_passed_manual_start_still_required");
    }
}
