package io.github.bogdanvelicu.kelpie.agent.scheduler;

import java.nio.file.Path;

/** File-backed facade for explicit schedule gating. Loads counters on construction (always disabled); saves on committed runs and safety latch. Never starts a run or timer. */
public final class ScheduleGateService {
    private final ScheduleGateStore store;
    private final ScheduleGateController controller;
    public ScheduleGateService(Path file) {
        this.store = new ScheduleGateStore(file);
        this.controller = store.load();
    }
    public synchronized void enable() { controller.enable(); }
    public synchronized void disable() { controller.disable(); }
    public synchronized void latchSafety() { controller.latchSafety(); store.save(controller); }
    public synchronized boolean isEnabled() { return controller.isEnabled(); }
    public synchronized boolean isSafetyLatched() { return controller.isSafetyLatched(); }
    public synchronized int runsToday() { return controller.runsToday(); }
    public synchronized GatedScheduler.Decision evaluate(long epochMs, GatedScheduler.Window window, boolean privateOrGarden,
            int maxRunsPerDay, double dailyCapUsd, double monthlyCapUsd, double estimatedRunCostUsd) {
        return controller.evaluate(epochMs, window, privateOrGarden, maxRunsPerDay, dailyCapUsd, monthlyCapUsd, estimatedRunCostUsd);
    }
    /** Explicit caller commit; only an allowed run is counted and durably saved before returning true. */
    public synchronized boolean commitRunStart(long epochMs, GatedScheduler.Window window, boolean privateOrGarden,
            int maxRunsPerDay, double dailyCapUsd, double monthlyCapUsd, double estimatedRunCostUsd) {
        boolean ok = controller.commitRunStart(epochMs, window, privateOrGarden, maxRunsPerDay, dailyCapUsd, monthlyCapUsd, estimatedRunCostUsd);
        if (ok) store.save(controller);
        return ok;
    }
}
