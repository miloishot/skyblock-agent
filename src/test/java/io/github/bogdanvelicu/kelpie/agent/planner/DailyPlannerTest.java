package io.github.bogdanvelicu.kelpie.agent.planner;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DailyPlannerTest {
    private static DriveModel mood(double energy) {
        EnumMap<DriveModel.Drive, Double> m = new EnumMap<>(DriveModel.Drive.class);
        for (DriveModel.Drive d : DriveModel.Drive.values()) m.put(d, 0.6);
        m.put(DriveModel.Drive.ENERGY, energy);
        return new DriveModel(m);
    }

    private static UtilityScorer.Candidate candidate(String id, Map<DriveModel.Drive, Double> affinity, double duration,
                                                     double cost, double risk, int reps) {
        return new UtilityScorer.Candidate(id, id + " title", affinity, Set.of(), duration, cost, risk, reps, 0.0, 1.0);
    }

    private static UtilityScorer.Candidate candidate(String id, Map<DriveModel.Drive, Double> affinity, double duration,
                                                     double cost, double risk, int reps, Set<String> prereqs, double priority) {
        return new UtilityScorer.Candidate(id, id + " title", affinity, prereqs, duration, cost, risk, reps, 0.0, priority);
    }

    @Test
    void sameSeedIsDeterministicAndWeightedChoiceIsNotPureArgmax() {
        DriveModel m = mood(0.8);
        List<UtilityScorer.Candidate> cs = List.of(
                candidate("mastery", Map.of(DriveModel.Drive.MASTERY, 0.8), 20, 1, 0.1, 0),
                candidate("curiosity", Map.of(DriveModel.Drive.CURIOSITY, 0.68), 25, 1, 0.1, 0),
                candidate("wealth", Map.of(DriveModel.Drive.WEALTH, 0.60), 30, 1, 0.1, 0),
                candidate("social", Map.of(DriveModel.Drive.SOCIAL, 0.2), 20, 1, 0.1, 0));
        SessionPlan first = DailyPlanner.plan(12, m, cs, Set.of(), 100, 90, 0);
        SessionPlan second = DailyPlanner.plan(12, m, cs, Set.of(), 100, 90, 0);
        assertEquals(first.primaryGoalId(), second.primaryGoalId());
        assertEquals(first.secondaryGoalIds(), second.secondaryGoalIds());
        assertEquals(first.whyToday(), second.whyToday());
        assertEquals(first.ranking(), second.ranking());
        String top = first.ranking().get(0).candidate().id();
        Set<String> chosen = new HashSet<>();
        boolean nonArgmax = false;
        for (long seed = 0; seed < 200; seed++) {
            SessionPlan p = DailyPlanner.plan(seed, m, cs, Set.of(), 100, 90, 0);
            chosen.add(p.primaryGoalId());
            nonArgmax |= !p.primaryGoalId().equals(top);
        }
        assertTrue(chosen.size() >= 2, "weighted top-3 choice should vary: " + chosen);
        assertTrue(nonArgmax, "at least one seed must choose a non-top-utility feasible goal");
    }

    @Test
    void unmetPrerequisitesOverDurationBudgetAndExcessRiskAreExcluded() {
        DriveModel m = mood(0.8);
        List<UtilityScorer.Candidate> cs = List.of(
                candidate("safe", Map.of(DriveModel.Drive.MASTERY, 0.7), 20, 2, 0.2, 0),
                candidate("locked", Map.of(DriveModel.Drive.MASTERY, 0.9), 20, 2, 0.1, 0, Set.of("garden"), 1.0),
                candidate("risky", Map.of(DriveModel.Drive.MASTERY, 0.9), 20, 2, 0.90, 0),
                candidate("long", Map.of(DriveModel.Drive.MASTERY, 0.9), 95, 2, 0.1, 0),
                candidate("costly", Map.of(DriveModel.Drive.MASTERY, 0.9), 20, 500, 0.1, 0));
        SessionPlan p = DailyPlanner.plan(5, m, cs, Set.of("not_garden"), 100, 60, 0);
        assertEquals("safe", p.primaryGoalId());
        assertFalse(p.empty());
        for (UtilityScorer.Scored s : p.ranking()) {
            if (!s.candidate().id().equals("safe")) assertEquals(0.0, s.utility(), 1e-9, s.candidate().id());
        }
        assertTrue(p.plannedCostUsd() <= p.availableBudgetUsd());
        assertTrue(p.totalDurationMinutes() <= p.maxDurationMinutes());
        assertTrue(p.envelope().requiresUserStart());
        assertFalse(p.envelope().unattendedScheduleAllowed());
        assertTrue(p.whyToday().contains("safe"));
        assertTrue(p.successCondition().contains("safe"));
        assertTrue(p.stopCondition().contains("Stop on safety incident"));
    }

    @Test
    void repetitionLowersUtilityAndNoveltyCanBeatAHighAffinityRepeatedGoal() {
        DriveModel m = mood(0.8);
        UtilityScorer.Candidate repeated = candidate("repeated", Map.of(DriveModel.Drive.CURIOSITY, 0.8), 20, 5, 0.2, 4);
        UtilityScorer.Candidate novel = candidate("novel", Map.of(DriveModel.Drive.CURIOSITY, 0.6), 20, 5, 0.2, 0);
        UtilityScorer.Candidate freshSame = candidate("fresh", Map.of(DriveModel.Drive.CURIOSITY, 0.8), 20, 5, 0.2, 0);
        UtilityScorer.Scored sr = UtilityScorer.score(repeated, m, Set.of(), 100, 60);
        UtilityScorer.Scored sn = UtilityScorer.score(novel, m, Set.of(), 100, 60);
        UtilityScorer.Scored sf = UtilityScorer.score(freshSame, m, Set.of(), 100, 60);
        assertTrue(sr.utility() < sf.utility(), "repetition should diminish utility");
        assertTrue(sn.utility() > sr.utility(), "novel goal should beat high-affinity repeated goal");
        assertTrue(sr.novelty() < sn.novelty());
    }

    @Test
    void lowEnergyAndFailuresShortenEnvelopeBreaksVaryAndStayInsideSession() {
        ActivityEnvelope.Envelope high = ActivityEnvelope.forSession(1, mood(0.9), 60, 0);
        ActivityEnvelope.Envelope low = ActivityEnvelope.forSession(1, mood(0.15), 60, 0);
        ActivityEnvelope.Envelope failed = ActivityEnvelope.forSession(1, mood(0.9), 60, 3);
        assertTrue(low.maxDurationMinutes() < high.maxDurationMinutes(), "low energy shortens");
        assertTrue(failed.maxDurationMinutes() < high.maxDurationMinutes(), "failures shorten");
        assertTrue(low.fatigue() > high.fatigue());
        assertTrue(high.maxDurationMinutes() <= 60);
        assertTrue(low.requiresUserStart() && !low.unattendedScheduleAllowed());
        Set<String> breakShapes = new HashSet<>();
        for (long seed = 1; seed <= 25; seed++) {
            ActivityEnvelope.Envelope e = ActivityEnvelope.forSession(seed, mood(0.8), 90, 0);
            breakShapes.add(e.breaks().toString());
            for (ActivityEnvelope.BreakWindow b : e.breaks()) {
                assertTrue(b.afterMinutes() < e.maxDurationMinutes(), "break after session end");
                assertTrue(b.durationMinutes() >= 2 && b.durationMinutes() <= 6);
            }
            assertTrue(e.microPauses() >= 1);
            assertFalse(e.unattendedScheduleAllowed());
        }
        assertTrue(breakShapes.size() > 1, "seeded break intervals should vary");
    }

    @Test
    void thirtyDaySimulationIsVariedFeasibleAndNeverAllowsUnattendedStart() {
        Map<String, Integer> repetitions = new java.util.HashMap<>();
        List<String> ids = List.of("farm", "explore", "mine", "trade", "socialize");
        Set<String> primaries = new HashSet<>();
        for (int day = 0; day < 30; day++) {
            long seed = 9000 + day * 73L;
            Map<DriveModel.Drive, Double> persisted = Map.of(DriveModel.Drive.CURIOSITY, ((day % 7) - 3) * 0.01);
            DriveModel m = MoodSampler.sample(seed ^ 0xABCDL, persisted);
            List<UtilityScorer.Candidate> cs = new ArrayList<>();
            cs.add(new UtilityScorer.Candidate("farm", "harvest crops", Map.of(DriveModel.Drive.WEALTH, 0.65, DriveModel.Drive.MASTERY, 0.55),
                    Set.of(), 25, 2.0, 0.20, repetitions.getOrDefault("farm", 0), 0.05, 1.0));
            cs.add(new UtilityScorer.Candidate("explore", "scout new area", Map.of(DriveModel.Drive.CURIOSITY, 0.80, DriveModel.Drive.PROGRESSION, 0.35),
                    Set.of(), 20, 1.0, 0.25, repetitions.getOrDefault("explore", 0), 0.0, 1.0));
            cs.add(new UtilityScorer.Candidate("mine", "gather ore", Map.of(DriveModel.Drive.PROGRESSION, 0.75, DriveModel.Drive.MASTERY, 0.45),
                    Set.of(), 20, 3.0, 0.30, repetitions.getOrDefault("mine", 0), -0.1, 1.0));
            cs.add(new UtilityScorer.Candidate("trade", "check market", Map.of(DriveModel.Drive.WEALTH, 0.85),
                    Set.of(), 10, 8.0, 0.35, repetitions.getOrDefault("trade", 0), 0.0, 1.0));
            cs.add(new UtilityScorer.Candidate("socialize", "try social goal", Map.of(DriveModel.Drive.SOCIAL, 0.7, DriveModel.Drive.CURIOSITY, 0.4),
                    Set.of("garden"), 15, 1.0, 0.2, repetitions.getOrDefault("socialize", 0), 0.0, 1.0));
            SessionPlan p = DailyPlanner.plan(seed, m, cs, Set.of(), 50.0, 90, day % 5 == 0 ? 1 : 0);
            assertFalse(p.empty(), "day " + day);
            assertTrue(ids.contains(p.primaryGoalId()));
            assertTrue(p.plannedCostUsd() <= 50.0 + 1e-9, "budget cap day " + day);
            assertTrue(p.totalDurationMinutes() <= p.maxDurationMinutes() + 1e-9, "duration cap day " + day);
            assertTrue(p.secondaryGoalIds().size() <= 1);
            assertTrue(p.envelope().requiresUserStart());
            assertFalse(p.envelope().unattendedScheduleAllowed());
            for (UtilityScorer.Scored s : p.ranking()) {
                assertTrue(s.candidate().risk() <= 0.75 || s.utility() == 0);
            }
            primaries.add(p.primaryGoalId());
            repetitions.merge(p.primaryGoalId(), 1, Integer::sum);
        }
        assertTrue(primaries.size() >= 2, "30 days should not repeat only one goal: " + primaries);
        assertFalse(primaries.contains("socialize"), "unmet prerequisite must not be selected");
    }
}
