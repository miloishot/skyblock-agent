package io.github.bogdanvelicu.kelpie.agent.ai.judgment;

import com.google.gson.JsonParser;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.bogdanvelicu.kelpie.agent.ai.JevClient;
import io.github.bogdanvelicu.kelpie.agent.memory.EventCodec;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Local-first, fail-closed judgment gate. Jev is called only for unresolved ambiguous cases with bounded/sanitized
 * state, asks one atomic question from JudgmentPolicy, and can never choose movement/commands. Low confidence,
 * timeout, malformed/HTTP error or missing key all return UNKNOWN, which callers must treat as stop/no auto-resume.
 * Results carry only a payload hash/model/usage, never raw chat or secrets.
 */
public final class JevGate {
    public enum Decision { SAFE, STOP, UNKNOWN }
    public record LocalAssessment(JudgmentPolicy.JudgmentKind kind, Decision localDecision, boolean resolvedLocally,
                                  boolean stateSupportsJev, String stateSummary) {
        public LocalAssessment {
            if (kind == null || localDecision == null) throw new IllegalArgumentException("kind/decision required");
            stateSummary = stateSummary == null ? "" : stateSummary;
        }
    }
    public record GateResult(Decision decision, String reason, boolean jevUsed, String payloadHash, String model,
                             double inputTokens, double outputTokens) {
        public GateResult {
            if (decision == null) throw new IllegalArgumentException("decision required");
        }
        public boolean blocking() { return decision != Decision.SAFE; }
    }

    private final JudgmentPolicy policy;
    private JevGate(JudgmentPolicy policy) { this.policy = policy; }
    public static JevGate of(JudgmentPolicy policy) { return new JevGate(policy); }
    public JudgmentPolicy policy() { return policy; }

    /**
     * Evaluate. Function is called at most once and only when local rules did not resolve and state supports Jev; it
     * receives the bounded, sanitized typed request (never full memory). It may return null/failed future; all failures
     * become UNKNOWN.
     */
    public CompletableFuture<GateResult> evaluate(LocalAssessment local, Function<JevClient.JevRequest, CompletableFuture<JevClient.JevResponse>> jevCall) {
        if (local == null) return CompletableFuture.completedFuture(result(Decision.UNKNOWN, "missing_local_assessment"));
        if (local.resolvedLocally()) return CompletableFuture.completedFuture(result(local.localDecision(), "resolved_locally"));
        if (!local.stateSupportsJev()) return CompletableFuture.completedFuture(result(Decision.UNKNOWN, "local_state_insufficient"));
        if (jevCall == null) return CompletableFuture.completedFuture(result(Decision.UNKNOWN, "cloud_disabled"));
        String safeState = sanitize(local.stateSummary());
        if (safeState.length() > policy.maxStateChars()) safeState = safeState.substring(0, policy.maxStateChars());
        if (safeState.isBlank()) return CompletableFuture.completedFuture(result(Decision.UNKNOWN, "local_state_insufficient"));
        String question = policy.questionFor(local.kind());
        String payloadHash = hash(policy.model() + "\n" + local.kind().name() + "\n" + question + "\n" + safeState);
        JsonArray questions = new JsonArray();
        JsonObject q = new JsonObject();
        q.addProperty("question", question);
        q.addProperty("kind", local.kind().name());
        questions.add(q);
        JevClient.JevRequest request = new JevClient.JevRequest(safeState, questions, "");
        CompletableFuture<JevClient.JevResponse> future;
        try {
            future = jevCall.apply(request);
        } catch (RuntimeException e) {
            return CompletableFuture.completedFuture(result(Decision.UNKNOWN, "jev_call_failed"));
        }
        if (future == null) return CompletableFuture.completedFuture(result(Decision.UNKNOWN, "cloud_disabled"));
        return future.orTimeout(policy.timeoutMs(), TimeUnit.MILLISECONDS)
                .handle((response, error) -> {
                    if (error != null) return result(Decision.UNKNOWN, "jev_timeout_or_error");
                    return decide(response, payloadHash);
                });
    }

    private GateResult decide(JevClient.JevResponse response, String payloadHash) {
        if (response == null || response.choice() == null || !response.choice().isJsonPrimitive()) return result(Decision.UNKNOWN, "jev_malformed_or_missing_score");
        String choice;
        double confidence;
        try {
            choice = response.choice().getAsString().trim().toUpperCase(Locale.ROOT);
            if (response.score() == null || !Double.isFinite(response.score()) || response.score() < 0 || response.score() > 1) {
                return result(Decision.UNKNOWN, "jev_malformed_or_missing_score");
            }
            confidence = response.score();
        } catch (RuntimeException e) {
            return result(Decision.UNKNOWN, "jev_malformed_or_missing_score");
        }
        if (!choice.equals("YES") && !choice.equals("NO")) return result(Decision.UNKNOWN, "jev_malformed_or_missing_score");
        if (confidence < policy.minConfidence()) return result(Decision.UNKNOWN, "jev_low_confidence", response, payloadHash);
        double suspicion = choice.equals("YES") ? confidence : 1.0 - confidence;
        if (suspicion >= policy.stopAt()) return new GateResult(Decision.STOP, "jev_suspicious", true, payloadHash, policy.model(), response.inputTokens(), response.outputTokens());
        if (suspicion <= policy.safeAt()) return new GateResult(Decision.SAFE, "jev_benign", true, payloadHash, policy.model(), response.inputTokens(), response.outputTokens());
        return new GateResult(Decision.UNKNOWN, "jev_uncertain_band", true, payloadHash, policy.model(), response.inputTokens(), response.outputTokens());
    }

    private GateResult result(Decision d, String reason) { return new GateResult(d, reason, false, "", policy.model(), 0, 0); }
    private GateResult result(Decision d, String reason, JevClient.JevResponse r) {
        return new GateResult(d, reason, true, "", policy.model(), r == null ? 0 : r.inputTokens(), r == null ? 0 : r.outputTokens());
    }
    private GateResult result(Decision d, String reason, JevClient.JevResponse r, String hash) {
        return new GateResult(d, reason, true, hash, policy.model(), r == null ? 0 : r.inputTokens(), r == null ? 0 : r.outputTokens());
    }

    private static String sanitize(String state) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("state", state == null ? "" : state);
        Map<String, Object> safe = EventCodec.sanitizeMap(m);
        return String.valueOf(safe.get("state"));
    }

    private static String hash(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
