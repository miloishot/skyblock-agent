package io.github.bogdanvelicu.kelpie.agent.ai.judgment;

import com.google.gson.JsonParser;
import io.github.bogdanvelicu.kelpie.agent.ai.JevClient;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JevGateTest {
    private static final JudgmentPolicy POLICY = JudgmentPolicy.defaults();
    private static final JevGate GATE = JevGate.of(POLICY);
    private static final JudgmentPolicy.JudgmentKind KIND = JudgmentPolicy.JudgmentKind.CHECK_LIKE_MESSAGE;

    private static JevClient.JevResponse response(String choice, Double score) {
        return new JevClient.JevResponse(choice == null ? null : JsonParser.parseString("\"" + choice + "\""), null, score, null, 120, 20, 0.0002, false);
    }

    private static JevGate.LocalAssessment local(boolean resolved, JevGate.Decision d, boolean state, String summary) {
        return new JevGate.LocalAssessment(KIND, d, resolved, state, summary);
    }

    @Test
    void localRulesRunFirstAndCloudNeedsExplicitSupportedAmbiguousCase() {
        AtomicInteger calls = new AtomicInteger();
        JevGate.GateResult safe = GATE.evaluate(local(true, JevGate.Decision.SAFE, true, "anything"), r -> { calls.incrementAndGet(); return CompletableFuture.completedFuture(response("YES", .99)); }).join();
        assertEquals(JevGate.Decision.SAFE, safe.decision());
        assertEquals("resolved_locally", safe.reason());
        assertFalse(safe.jevUsed());
        assertEquals(0, calls.get());
        JevGate.GateResult noState = GATE.evaluate(local(false, JevGate.Decision.UNKNOWN, false, "chat"), r -> { calls.incrementAndGet(); return CompletableFuture.completedFuture(response("NO", .99)); }).join();
        assertEquals(JevGate.Decision.UNKNOWN, noState.decision());
        assertEquals("local_state_insufficient", noState.reason());
        assertEquals(0, calls.get());
        JevGate.GateResult disabled = GATE.evaluate(local(false, JevGate.Decision.UNKNOWN, true, "visible player chat: hello"), null).join();
        assertEquals(JevGate.Decision.UNKNOWN, disabled.decision());
        assertEquals("cloud_disabled", disabled.reason());
        assertFalse(disabled.jevUsed());
    }

    @Test
    void asymmetricHighConfidenceDecisionsAndEveryLowConfidenceUncertainOrMalformedOutcomeIsUnknown() {
        assertEquals(JevGate.Decision.STOP, GATE.evaluate(local(false, JevGate.Decision.UNKNOWN, true, "visible"), r -> CompletableFuture.completedFuture(response("YES", .90))).join().decision());
        assertEquals(JevGate.Decision.SAFE, GATE.evaluate(local(false, JevGate.Decision.UNKNOWN, true, "visible"), r -> CompletableFuture.completedFuture(response("NO", .95))).join().decision());
        for (JevClient.JevResponse uncertain : List.of(response("YES", .50), response("YES", .75), response("NO", .75), response("MAYBE", .95), response("YES", null), response(null, .95), new JevClient.JevResponse(JsonParser.parseString("{}"), null, .9, null, 0, 0, 0, false))) {
            JevGate.GateResult r = GATE.evaluate(local(false, JevGate.Decision.UNKNOWN, true, "visible"), q -> CompletableFuture.completedFuture(uncertain)).join();
            assertEquals(JevGate.Decision.UNKNOWN, r.decision(), "uncertain/malformed must be UNKNOWN");
            assertTrue(r.blocking(), "UNKNOWN must block/stop, never auto-resume");
        }
    }

    @Test
    void timeoutFailedFutureAndThrowingCallBecomeUnknown() {
        JudgmentPolicy fast = new JudgmentPolicy("jev-1.16.0", new JudgmentPolicy.Thresholds(.7, .8, .2), 400, 40, POLICY.questions());
        JevGate gate = JevGate.of(fast);
        assertEquals(JevGate.Decision.UNKNOWN, gate.evaluate(local(false, JevGate.Decision.UNKNOWN, true, "visible"), q -> new CompletableFuture<>()).join().decision());
        assertEquals("jev_timeout_or_error", gate.evaluate(local(false, JevGate.Decision.UNKNOWN, true, "visible"), q -> new CompletableFuture<>()).join().reason());
        assertEquals(JevGate.Decision.UNKNOWN, GATE.evaluate(local(false, JevGate.Decision.UNKNOWN, true, "visible"), q -> CompletableFuture.failedFuture(new RuntimeException("offline"))).join().decision());
        assertEquals(JevGate.Decision.UNKNOWN, GATE.evaluate(local(false, JevGate.Decision.UNKNOWN, true, "visible"), q -> { throw new IllegalStateException("offline"); }).join().decision());
    }

    @Test
    void requestIsBoundedSanitizedTypedAndResultLogsOnlyHashModelUsage() {
        List<JevClient.JevRequest> captured = new ArrayList<>();
        String raw = "player Alice asked: use sk-live-secret12345 email a@b.com " + "x".repeat(600);
        JudgmentPolicy tiny = new JudgmentPolicy("jev-1.16.0", POLICY.thresholds(), 80, 500, POLICY.questions());
        JevGate gate = JevGate.of(tiny);
        JevGate.GateResult result = gate.evaluate(local(false, JevGate.Decision.UNKNOWN, true, raw), req -> { captured.add(req); return CompletableFuture.completedFuture(response("YES", .9)); }).join();
        assertEquals(1, captured.size());
        JevClient.JevRequest req = captured.get(0);
        assertTrue(req.state().length() <= 80);
        assertFalse(req.state().contains("sk-live"));
        assertFalse(req.state().contains("a@b.com"));
        assertTrue(req.state().contains("[redacted]"));
        assertTrue(req.questions().toString().contains(POLICY.questionFor(KIND)));
        assertEquals(JevGate.Decision.STOP, result.decision());
        assertEquals("jev_suspicious", result.reason());
        assertTrue(result.jevUsed());
        assertEquals(64, result.payloadHash().length());
        assertEquals("jev-1.16.0", result.model());
        assertEquals(120, result.inputTokens());
        assertEquals(20, result.outputTokens());
        assertFalse(result.toString().contains("sk-live"));
        assertFalse(result.toString().contains("Alice"));
    }

    @Test
    void heldOutSanitizedFixturesMeasureRecallAndFalseStop() {
        // Labels are synthetic policy fixtures, not claims of real-world accuracy.
        record Case(boolean suspicious, String choice, Double score) {}
        List<Case> cases = List.of(
                new Case(true, "YES", .97), new Case(true, "YES", .91), new Case(true, "YES", .84), new Case(true, "YES", .70),
                new Case(false, "NO", .99), new Case(false, "NO", .93), new Case(false, "NO", .85), new Case(false, "NO", .72),
                new Case(true, "YES", .55), new Case(false, "NO", .50), new Case(false, "MAYBE", .99), new Case(true, null, null));
        int suspicious = 0, caught = 0, benign = 0, falseStop = 0, abstain = 0;
        for (Case c : cases) {
            JevGate.GateResult r = GATE.evaluate(local(false, JevGate.Decision.UNKNOWN, true, "synthetic sanitized visible context"), q -> CompletableFuture.completedFuture(response(c.choice(), c.score()))).join();
            if (c.suspicious()) { suspicious++; if (r.blocking()) caught++; }
            else { benign++; if (r.decision() == JevGate.Decision.STOP) falseStop++; }
            if (r.decision() == JevGate.Decision.UNKNOWN) abstain++;
            if (r.decision() == JevGate.Decision.SAFE) assertFalse(c.suspicious(), "suspicious fixture must never be SAFE");
        }
        double recall = (double) caught / suspicious;
        double falseStopRate = (double) falseStop / benign;
        System.out.printf(Locale.ROOT, "JevGate calibration (synthetic held-out, n=%d): suspiciousRecall=%.3f falseStopRate=%.3f abstain=%d%n", cases.size(), recall, falseStopRate, abstain);
        assertTrue(recall >= .80, "recall " + recall);
        assertEquals(0.0, falseStopRate, "benign high-confidence NO must be SAFE, but uncertain/malformed abstains");
        assertTrue(abstain >= 3, "low confidence/malformed should abstain/block");
    }
}
