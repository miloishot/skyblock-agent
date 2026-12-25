package io.github.bogdanvelicu.kelpie.agent.planner;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Human activity envelope: fatigue and recent failures shorten the session; breaks/micro-pauses are varied with a
 * seeded draw. It only plans a session on explicit user start; unattended scheduling is never allowed in this phase.
 */
public final class ActivityEnvelope {
    public record BreakWindow(int afterMinutes, int durationMinutes) {
        public BreakWindow {
            if (afterMinutes <= 0 || durationMinutes <= 0) throw new IllegalArgumentException("break window must be positive");
        }
    }

    public record Envelope(int maxDurationMinutes, int breakCount, List<BreakWindow> breaks, int microPauses,
                           double fatigue, boolean requiresUserStart, boolean unattendedScheduleAllowed) {
        public Envelope {
            breaks = List.copyOf(breaks);
        }
    }

    private ActivityEnvelope() {
    }

    public static Envelope forSession(long seed, DriveModel mood, int requestedMaxMinutes, int failuresSoFar) {
        if (mood == null) throw new IllegalArgumentException("mood required");
        if (requestedMaxMinutes < 5 || requestedMaxMinutes > 480) throw new IllegalArgumentException("requested duration must be 5..480 minutes");
        int failures = Math.clamp(failuresSoFar, 0, 10);
        double fatigue = Math.clamp((1.0 - mood.level(DriveModel.Drive.ENERGY)) * 0.65 + failures * 0.11, 0, 0.90);
        int maxDuration = Math.max(5, (int) Math.round(requestedMaxMinutes * (1.0 - 0.50 * fatigue)));
        SplittableRandom r = new SplittableRandom(seed ^ 0x3C6EF372FE94F82BL);
        int baseInterval = Math.max(8, (int) Math.round((26 - 8 * fatigue + r.nextInt(7)) * 0.8));
        List<BreakWindow> breaks = new ArrayList<>();
        int at = baseInterval;
        while (at < maxDuration - 3 && breaks.size() < 6) {
            int duration = (2 + r.nextInt(3)) + (fatigue > 0.55 ? 1 : 0);
            breaks.add(new BreakWindow(at, Math.min(duration, 6)));
            at += baseInterval + r.nextInt(6) - 2;
            if (at <= 1) at = 2;
        }
        int micro = Math.max(1, (int) Math.ceil(maxDuration / 15.0 * (1.0 + fatigue * 0.6)));
        return new Envelope(maxDuration, breaks.size(), List.copyOf(breaks), micro, fatigue, true, false);
    }
}
