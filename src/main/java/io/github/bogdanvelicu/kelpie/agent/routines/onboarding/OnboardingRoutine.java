package io.github.bogdanvelicu.kelpie.agent.routines.onboarding;

import java.util.Locale;
import java.util.Set;

/**
 * Pure observed-state action machine for the proposed fresh-profile starter slice. It is NOT registered/verified
 * for live play until Task23 recon confirms the real UI. It emits only walk/interact/verified-click/portal actions,
 * never chat commands or hardcoded coordinates; unknown screens/options/entities/timeouts/panic stop immediately.
 */
public final class OnboardingRoutine {
    public enum Action { NONE, WALK_TO_JERRY, INTERACT_JERRY, WAIT_DIALOG, CLICK_VERIFIED_OPTION, WALK_TO_MINION, COLLECT_MINION, WALK_TO_PORTAL, USE_PORTAL, WAIT_HUB, DONE, STOP }
    public enum State { APPROACH_JERRY, WAIT_DIALOG, VERIFY_OBJECTIVE, APPROACH_MINION, VERIFY_COLLECT, APPROACH_PORTAL, WAIT_HUB, DONE, STOPPED }
    public record Observation(String worldScope, boolean privateIsland, boolean jerryVisible, double distanceToJerry,
                              boolean dialogueOpen, String dialogueOption, String screenTitle, boolean objectiveComplete,
                              boolean minionVisible, double distanceToMinion, boolean minionCollected,
                              double distanceToPortal, boolean inHub, boolean unexpectedPlayer, boolean safetyStop) {
        public Observation {
            worldScope = worldScope == null ? "" : worldScope;
            dialogueOption = dialogueOption == null ? "" : dialogueOption;
            screenTitle = screenTitle == null ? "" : screenTitle;
            if (!Double.isFinite(distanceToJerry) || !Double.isFinite(distanceToMinion) || !Double.isFinite(distanceToPortal))
                throw new IllegalArgumentException("distances must be finite");
        }
    }
    public record Decision(Action action, State state, String reason) {
        public boolean terminal() { return state == State.DONE || state == State.STOPPED; }
    }
    private static final Set<String> VERIFIED_OPTIONS = Set.of("talk to jerry", "continue", "okay", "ok", "next", "claim");
    private static final Set<String> VERIFIED_TITLES = Set.of("", "objective", "objective complete", "quest", "quest complete", "reward", "jerry");
    private State state = State.APPROACH_JERRY;
    private int ticksInState, retries;
    private String stopReason = "";

    public synchronized void reset() { state = State.APPROACH_JERRY; ticksInState = 0; retries = 0; stopReason = ""; }
    public synchronized State state() { return state; }
    public synchronized String stopReason() { return stopReason; }

    public synchronized Decision observe(Observation o) {
        if (state == State.DONE) return new Decision(Action.NONE, state, "done");
        if (state == State.STOPPED) return new Decision(Action.NONE, state, "stopped:" + stopReason);
        if (o == null) return stop("missing_observation");
        if (o.safetyStop()) return stop("safety_stop");
        if (o.unexpectedPlayer()) return stop("unexpected_player_interaction");
        if (state != State.WAIT_HUB && state != State.DONE) {
            String scope = o.worldScope().toLowerCase(Locale.ROOT);
            if (!o.privateIsland() || !(scope.contains("private") || scope.contains("island"))) return stop("wrong_world_scope");
        }
        ticksInState++;
        if (ticksInState > 200) return stop("step_timeout");
        return switch (state) {
            case APPROACH_JERRY -> {
                if (!o.jerryVisible()) yield stop("missing_jerry");
                if (o.distanceToJerry() > 4.0) yield new Decision(Action.WALK_TO_JERRY, state, "approach_jerry");
                advance(State.WAIT_DIALOG);
                yield new Decision(Action.INTERACT_JERRY, state, "in_range_interact_jerry");
            }
            case WAIT_DIALOG -> {
                if (!o.dialogueOpen()) yield new Decision(Action.WAIT_DIALOG, state, "waiting_for_dialog");
                String option = o.dialogueOption().trim().toLowerCase(Locale.ROOT);
                if (!VERIFIED_OPTIONS.contains(option)) yield stop("unknown_dialog_option");
                advance(State.VERIFY_OBJECTIVE);
                yield new Decision(Action.CLICK_VERIFIED_OPTION, state, "verified_option:" + option);
            }
            case VERIFY_OBJECTIVE -> {
                String title = o.screenTitle().trim().toLowerCase(Locale.ROOT);
                if (!VERIFIED_TITLES.contains(title)) yield stop("unexpected_screen");
                if (!o.objectiveComplete()) {
                    if (ticksInState > 40) yield stop("objective_timeout");
                    yield new Decision(Action.WAIT_DIALOG, state, "waiting_objective_verification");
                }
                advance(State.APPROACH_MINION);
                yield new Decision(Action.NONE, state, "objective_verified");
            }
            case APPROACH_MINION -> {
                if (!o.minionVisible()) yield stop("missing_starter_minion");
                if (o.distanceToMinion() > 4.0) yield new Decision(Action.WALK_TO_MINION, state, "approach_minion");
                advance(State.VERIFY_COLLECT);
                yield new Decision(Action.COLLECT_MINION, state, "collect_minion_output");
            }
            case VERIFY_COLLECT -> {
                if (!o.minionCollected()) {
                    if (ticksInState > 40) yield stop("collect_timeout");
                    yield new Decision(Action.COLLECT_MINION, state, "waiting_collect_verification");
                }
                advance(State.APPROACH_PORTAL);
                yield new Decision(Action.NONE, state, "minion_collect_verified");
            }
            case APPROACH_PORTAL -> {
                if (o.distanceToPortal() > 3.0) yield new Decision(Action.WALK_TO_PORTAL, state, "approach_hub_portal");
                advance(State.WAIT_HUB);
                yield new Decision(Action.USE_PORTAL, state, "use_verified_portal");
            }
            case WAIT_HUB -> {
                if (o.inHub()) {
                    state = State.DONE;
                    yield new Decision(Action.DONE, state, "hub_arrival_verified");
                }
                if (ticksInState > 200) yield stop("portal_timeout");
                yield new Decision(Action.WAIT_HUB, state, "waiting_hub_arrival");
            }
            case DONE, STOPPED -> new Decision(Action.NONE, state, "terminal");
        };
    }

    private void advance(State next) { state = next; ticksInState = 0; }
    private Decision stop(String reason) { state = State.STOPPED; stopReason = reason; return new Decision(Action.STOP, state, reason); }
}
