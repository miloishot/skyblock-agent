package io.github.bogdanvelicu.kelpie.agent.safety;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class SafetyProtocolTest {
    private static final Instant T = Instant.parse("2026-12-25T12:00:00Z");
    private static final CheckDetector.Signals SAFE = new CheckDetector.Signals(false,false,false,false,false,false,false,false,false,false,false,false,false,false,false,false);
    private static final WorldChangeDetector.WorldFingerprint WORLD = new WorldChangeDetector.WorldFingerprint("hypixel","overworld","Private Island","Your Island",101L);
    private static final PlayerObservationDetector.Observation ALONE = new PlayerObservationDetector.Observation(true,false,0,99,false,0,false,0);

    private static CheckDetector.Signals signal(int i) {
        return switch (i) {
            case 0 -> new CheckDetector.Signals(true,false,false,false,false,false,false,false,false,false,false,false,false,false,false,false);
            case 1 -> new CheckDetector.Signals(false,true,false,false,false,false,false,false,false,false,false,false,false,false,false,false);
            case 2 -> new CheckDetector.Signals(false,false,true,false,false,false,false,false,false,false,false,false,false,false,false,false);
            case 3 -> new CheckDetector.Signals(false,false,false,true,false,false,false,false,false,false,false,false,false,false,false,false);
            case 4 -> new CheckDetector.Signals(false,false,false,false,true,false,false,false,false,false,false,false,false,false,false,false);
            case 5 -> new CheckDetector.Signals(false,false,false,false,false,true,false,false,false,false,false,false,false,false,false,false);
            case 6 -> new CheckDetector.Signals(false,false,false,false,false,false,true,false,false,false,false,false,false,false,false,false);
            case 7 -> new CheckDetector.Signals(false,false,false,false,false,false,false,true,false,false,false,false,false,false,false,false);
            case 8 -> new CheckDetector.Signals(false,false,false,false,false,false,false,false,true,false,false,false,false,false,false,false);
            case 9 -> new CheckDetector.Signals(false,false,false,false,false,false,false,false,false,true,false,false,false,false,false,false);
            case 10 -> new CheckDetector.Signals(false,false,false,false,false,false,false,false,false,false,true,false,false,false,false,false);
            case 11 -> new CheckDetector.Signals(false,false,false,false,false,false,false,false,false,false,false,true,false,false,false,false);
            case 12 -> new CheckDetector.Signals(false,false,false,false,false,false,false,false,false,false,false,false,true,false,false,false);
            case 13 -> new CheckDetector.Signals(false,false,false,false,false,false,false,false,false,false,false,false,false,true,false,false);
            case 14 -> new CheckDetector.Signals(false,false,false,false,false,false,false,false,false,false,false,false,false,false,true,false);
            case 15 -> new CheckDetector.Signals(false,false,false,false,false,false,false,false,false,false,false,false,false,false,false,true);
            default -> throw new IllegalArgumentException();
        };
    }

    @Test
    void everyHardSignalStopsWithSpecificCodeAndNoSignalIsSafe() {
        String[] codes = {"PANIC_KEY","FOCUS_LOST","DISCONNECTED","DEATH","WORLD_CHANGED","CONTROL_ANOMALY","CONTROL_ANOMALY","HELD_SLOT_CHANGED","UNEXPECTED_SCREEN","HEALTH_DANGER","HEALTH_DANGER","INVENTORY_ANOMALY","PURSE_ANOMALY","REPEATED_ACTION_FAILURE","MARKET_MISMATCH","CHECK_LIKE_CHAT"};
        assertFalse(CheckDetector.detect(SAFE).stop());
        for (int i = 0; i < codes.length; i++) {
            CheckDetector.Finding f = CheckDetector.detect(signal(i));
            assertTrue(f.stop(), "signal " + i);
            assertEquals(codes[i], f.code(), "signal " + i);
        }
        assertTrue(CheckDetector.detect(null).stop(), "missing snapshot fails closed");
    }

    @Test
    void worldDetectorFirstBaselineSafeThenAnyFieldChangeStops() {
        WorldChangeDetector d = new WorldChangeDetector();
        assertFalse(d.detect(null, WORLD).stop());
        assertFalse(d.detect(WORLD, WORLD).stop());
        assertTrue(d.detect(WORLD, new WorldChangeDetector.WorldFingerprint("hypixel","overworld","Private Island","Your Island",102L)).stop());
        assertTrue(d.detect(WORLD, new WorldChangeDetector.WorldFingerprint("hypixel","the_nether","Private Island","Your Island",101L)).stop());
        assertTrue(d.detect(WORLD, new WorldChangeDetector.WorldFingerprint("hypixel","overworld","Garden","Garden",101L)).stop());
        assertTrue(d.detect(WORLD, null).stop());
    }

    @Test
    void watcherOnlyStopsForSustainedCloseFollowingInPrivateOrGardenNotHubBystanders() {
        PlayerObservationDetector d = new PlayerObservationDetector();
        PlayerObservationDetector.Observation follow = new PlayerObservationDetector.Observation(true,false,1,5,true,10,false,0);
        assertEquals("CLOSE_WATCHER_PRIVATE_AREA", d.detect(follow).code());
        assertTrue(d.detect(new PlayerObservationDetector.Observation(true,false,1,5,false,0,false,19)).stop() == false);
        assertTrue(d.detect(new PlayerObservationDetector.Observation(true,false,1,5,false,0,true,20)).stop());
        assertFalse(d.detect(new PlayerObservationDetector.Observation(true,false,1,5,true,99,true,99)).stop() == false);
        PlayerObservationDetector.Observation hub = new PlayerObservationDetector.Observation(false,true,20,2,true,99,true,99);
        assertFalse(d.detect(hub).stop(), "Hub bystanders never trigger");
        assertFalse(d.detect(new PlayerObservationDetector.Observation(true,false,1,20,true,99,true,99)).stop(), "far player not close");
        assertFalse(d.detect(new PlayerObservationDetector.Observation(true,false,0,1,true,99,true,99)).stop(), "no other player");
    }

    private static final class FakeActuator implements StopProtocol.Actuator {
        final List<String> calls = new ArrayList<>();
        boolean pendingRepliesCancelled;
        boolean automationBlocked;
        boolean releaseThrows;
        @Override public void cancelOwnedRoutinesAndModules(String r) { calls.add("cancelModules"); }
        @Override public void cancelPendingReplies(String r) { pendingRepliesCancelled = true; calls.add("cancelReplies"); }
        @Override public void cancelOwnedRotations(String r) { calls.add("cancelRotations"); }
        @Override public void releaseAllOwnedInputs(String r) { calls.add("releaseInputs"); if (releaseThrows) throw new IllegalStateException("release failed"); }
        @Override public void keepGameOpen() { calls.add("keepOpen"); }
        @Override public void blockFurtherAutomation(String r) { automationBlocked = true; calls.add("blockAutomation"); }
        @Override public void onAlert(AlertService.Alert alert) { calls.add("alert"); }
        @Override public void journalIncident(AlertService.Alert alert) { calls.add("journal"); }
    }

    @Test
    void stopLatchCancelsEverythingReleasesInputsBlocksAutomationAndNeedsExplicitUserReset() {
        FakeActuator act = new FakeActuator();
        AlertService alerts = new AlertService(true, true);
        StopProtocol p = new StopProtocol(act, alerts);
        assertTrue(p.automationAllowed());
        StopProtocol.StopOutcome safe = p.evaluate(SAFE, ALONE, WORLD, WORLD, T);
        assertFalse(safe.stopped());
        assertTrue(act.calls.isEmpty());
        StopProtocol.StopOutcome out = p.evaluate(signal(0), ALONE, WORLD, WORLD, T);
        assertTrue(out.stopped());
        assertTrue(p.tripped());
        assertFalse(p.automationAllowed());
        assertTrue(act.automationBlocked);
        assertTrue(act.pendingRepliesCancelled);
        assertTrue(act.calls.containsAll(List.of("cancelModules","cancelReplies","cancelRotations","releaseInputs","keepOpen","blockAutomation","alert","journal")));
        assertEquals("PANIC_KEY", p.latchedFinding().code());
        assertEquals(1, alerts.alerts().size());
        assertTrue(alerts.alerts().get(0).soundRequested());
        assertTrue(alerts.alerts().get(0).screenshotRequested());
        int calls = act.calls.size();
        assertTrue(p.evaluate(SAFE, ALONE, WORLD, WORLD, T).stopped(), "tripped latch blocks even safe input");
        assertEquals("already_tripped", p.evaluate(SAFE, ALONE, WORLD, WORLD, T).reason());
        assertEquals(calls, act.calls.size(), "no additional actuator calls while already latched");
        p.userReset();
        assertTrue(p.automationAllowed());
        assertFalse(p.evaluate(SAFE, ALONE, WORLD, WORLD, T).stopped());
        assertEquals(calls, act.calls.size(), "user reset itself performs no hidden action");
    }

    @Test
    void throwingActuatorStepNeverSkipsRemainingCleanupAndWatcherTripsRegistry() {
        FakeActuator act = new FakeActuator();
        act.releaseThrows = true;
        StopProtocol p = new StopProtocol(act, new AlertService(false, false));
        PlayerObservationDetector.Observation watcher = new PlayerObservationDetector.Observation(true,false,1,4,true,15,false,0);
        StopProtocol.StopOutcome out = p.evaluate(SAFE, watcher, WORLD, WORLD, T);
        assertTrue(out.stopped());
        assertEquals("CLOSE_WATCHER_PRIVATE_AREA", p.latchedFinding().code());
        assertTrue(act.calls.contains("keepOpen"));
        assertTrue(act.calls.contains("blockAutomation"));
        assertTrue(act.calls.contains("cancelRotations"));
        assertTrue(act.calls.contains("cancelReplies"));
        assertTrue(act.calls.contains("alert"));
        assertTrue(act.calls.contains("journal"));
        assertEquals(1, act.calls.stream().filter("releaseInputs"::equals).count());
        assertFalse(p.evaluate(SAFE, watcher, WORLD, WORLD, T).reason().equals("tripped"));
    }
}
