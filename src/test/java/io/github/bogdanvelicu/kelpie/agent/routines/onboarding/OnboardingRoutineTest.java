package io.github.bogdanvelicu.kelpie.agent.routines.onboarding;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class OnboardingRoutineTest {
    private static OnboardingRoutine.Observation obs(String scope, boolean priv, boolean jv, double dj, boolean dlg, String opt,
                                                     String title, boolean obj, boolean mv, double dm, boolean mc, double dp,
                                                     boolean hub, boolean unexpected, boolean safety) {
        return new OnboardingRoutine.Observation(scope, priv, jv, dj, dlg, opt, title, obj, mv, dm, mc, dp, hub, unexpected, safety);
    }

    @Test
    void syntheticHappyPathTraversesStarterSliceThenHubVerification() {
        OnboardingRoutine r = new OnboardingRoutine();
        var d = r.observe(obs("private_island", true, true, 10, false, "", "", false, false, 99, false, 99, false, false, false));
        assertEquals(OnboardingRoutine.Action.WALK_TO_JERRY, d.action());
        d = r.observe(obs("private_island", true, true, 2, false, "", "", false, false, 99, false, 99, false, false, false));
        assertEquals(OnboardingRoutine.Action.INTERACT_JERRY, d.action());
        d = r.observe(obs("private_island", true, true, 2, true, "Talk to Jerry", "", false, false, 99, false, 99, false, false, false));
        assertEquals(OnboardingRoutine.Action.CLICK_VERIFIED_OPTION, d.action());
        assertEquals("verified_option:talk to jerry", d.reason());
        d = r.observe(obs("private_island", true, true, 2, false, "", "Objective", true, false, 99, false, 99, false, false, false));
        assertEquals(OnboardingRoutine.Action.NONE, d.action());
        assertEquals(OnboardingRoutine.State.APPROACH_MINION, d.state());
        d = r.observe(obs("private_island", true, true, 2, false, "", "", false, true, 5, false, 99, false, false, false));
        assertEquals(OnboardingRoutine.Action.WALK_TO_MINION, d.action());
        d = r.observe(obs("private_island", true, true, 2, false, "", "", false, true, 2, false, 99, false, false, false));
        assertEquals(OnboardingRoutine.Action.COLLECT_MINION, d.action());
        d = r.observe(obs("private_island", true, true, 2, false, "", "", false, true, 2, true, 99, false, false, false));
        assertEquals("minion_collect_verified", d.reason());
        d = r.observe(obs("private_island", true, true, 2, false, "", "", false, true, 2, true, 10, false, false, false));
        assertEquals(OnboardingRoutine.Action.WALK_TO_PORTAL, d.action());
        d = r.observe(obs("private_island", true, true, 2, false, "", "", false, true, 2, true, 2, false, false, false));
        assertEquals(OnboardingRoutine.Action.USE_PORTAL, d.action());
        d = r.observe(obs("private_island", true, true, 2, false, "", "", false, true, 2, true, 2, false, false, false));
        assertEquals(OnboardingRoutine.Action.WAIT_HUB, d.action());
        d = r.observe(obs("hub", false, false, 99, false, "", "", false, false, 99, false, 99, true, false, false));
        assertEquals(OnboardingRoutine.Action.DONE, d.action());
        assertEquals(OnboardingRoutine.State.DONE, r.state());
        assertTrue(d.terminal());
        var after = r.observe(obs("hub", false, false, 99, false, "", "", false, false, 99, false, 99, true, false, false));
        assertEquals(OnboardingRoutine.Action.NONE, after.action());
        r.reset();
        assertEquals(OnboardingRoutine.State.APPROACH_JERRY, r.state());
        assertEquals(OnboardingRoutine.Action.WALK_TO_JERRY, r.observe(obs("private_island", true, true, 10, false, "", "", false, false, 99, false, 99, false, false, false)).action());
    }

    @Test
    void unknownOptionsScreensEntitiesWrongScopeUnexpectedPlayerSafetyAndTimeoutsStop() {
        OnboardingRoutine r = new OnboardingRoutine();
        assertEquals("wrong_world_scope", r.observe(obs("hub", false, true, 2, false, "", "", false, true, 2, false, 2, false, false, false)).reason());
        r.reset();
        assertEquals("missing_jerry", r.observe(obs("private_island", true, false, 2, false, "", "", false, true, 2, false, 2, false, false, false)).reason());
        r.reset(); r.observe(obs("private_island", true, true, 2, false, "", "", false, true, 2, false, 2, false, false, false));
        assertEquals("unknown_dialog_option", r.observe(obs("private_island", true, true, 2, true, "Give me admin", "", false, true, 2, false, 2, false, false, false)).reason());
        r.reset(); r.observe(obs("private_island", true, true, 2, false, "", "", false, true, 2, false, 2, false, false, false));
        r.observe(obs("private_island", true, true, 2, true, "continue", "", false, true, 2, false, 2, false, false, false));
        assertEquals("unexpected_screen", r.observe(obs("private_island", true, true, 2, false, "", "Bank", true, true, 2, false, 2, false, false, false)).reason());
        r.reset(); r.observe(obs("private_island", true, true, 2, false, "", "", false, true, 2, false, 2, false, false, false));
        assertEquals("unexpected_player_interaction", r.observe(obs("private_island", true, true, 2, false, "", "", false, true, 2, false, 2, false, true, false)).reason());
        r.reset();
        assertEquals("safety_stop", r.observe(obs("private_island", true, true, 2, false, "", "", false, true, 2, false, 2, false, false, true)).reason());
        r.reset();
        for (int i = 0; i < 201; i++) r.observe(obs("private_island", true, true, 10, false, "", "", false, true, 2, false, 2, false, false, false));
        assertEquals(OnboardingRoutine.State.STOPPED, r.state());
        assertTrue(r.stopReason().contains("timeout"));
        var terminal = r.observe(obs("private_island", true, true, 2, false, "", "", false, true, 2, false, 2, false, false, false));
        assertEquals(OnboardingRoutine.Action.NONE, terminal.action());
        assertEquals("stopped:step_timeout", terminal.reason());
    }

    @Test
    void syntheticFixtureLoadsAndIsExplicitlyMarkedUnverified() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/agent/onboarding/fresh_profile_sequence.json")) {
            assertNotNull(in, "fixture resource missing");
            JsonObject root = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals(1, root.get("schemaVersion").getAsInt());
            assertFalse(root.get("verifiedLive").getAsBoolean(), "must not claim live recon");
            assertTrue(root.get("source").getAsString().contains("synthetic-unverified"));
            assertEquals(7, root.getAsJsonArray("steps").size());
        }
    }
}
