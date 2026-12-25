package io.github.bogdanvelicu.kelpie.agent.ai;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiClientsAndLedgerTest {
    @TempDir Path temp;
    private static final PricingTable ONE_TO_ONE = new PricingTable(Map.of("jev-1.16.0", new PricingTable.ModelPrice(1, 1),
            "deepseek-flash", new PricingTable.ModelPrice(1, 2)), "fixture");

    private static final class FakeTransport implements AiTransport {
        final Deque<Response> responses = new ArrayDeque<>();
        final List<String> bodies = new ArrayList<>();
        final List<Map<String, String>> headers = new ArrayList<>();
        @Override public CompletableFuture<Response> postJson(URI uri, String body, Map<String, String> h, boolean idempotent) {
            bodies.add(body); headers.add(Map.copyOf(h));
            Response r = responses.pollFirst();
            if (r == null) throw new AssertionError("unexpected transport call");
            return CompletableFuture.completedFuture(r);
        }
    }

    private SpendLedger ledger(double budget) throws Exception {
        return SpendLedger.open(temp.resolve("ledger.json"), budget, ZoneId.of("UTC"));
    }

    private static AiException failure(Runnable r) {
        Throwable t = assertThrows(CompletionException.class, r::run).getCause();
        assertTrue(t instanceof AiException, "expected AiException but was " + t);
        return (AiException) t;
    }

    @Test
    void jevParsesTypedFieldsRecordsActualCostAndCachesIdenticalRequests() throws Exception {
        SpendLedger ledger = ledger(5.0);
        FakeTransport t = new FakeTransport();
        t.responses.add(new AiTransport.Response(200, "{\"choice\":\"yes\",\"noul\":0.91,\"score\":0.8,\"box\":[1,2,3,4],"
                + "\"usage\":{\"input_tokens\":1000,\"output_tokens\":500}}", Map.of()));
        JevClient client = new JevClient(JevClient.endpoint("http://127.0.0.1:1"), JevClient.PINNED_MODEL, "sk-test-secret",
                ONE_TO_ONE, ledger, t);
        JevClient.JevRequest q = new JevClient.JevRequest("visible context", JsonParser.parseString("[{\"question\":\"is_under_attack\"}]"), "");
        JevClient.JevResponse r = client.ask(q).join();
        assertEquals("yes", r.choice().getAsString());
        assertEquals(0.91, r.noul(), 0.0001);
        assertEquals(0.8, r.score(), 0.0001);
        assertEquals(4, r.box().getAsJsonArray().size());
        assertEquals(1000, r.inputTokens());
        assertEquals(500, r.outputTokens());
        assertEquals(0.0015, r.costUsd(), 1e-9);
        assertFalse(r.cached());
        assertEquals(0.0015, ledger.spentUsd(Instant.now()), 1e-9);
        assertEquals(1, t.bodies.size());
        String body = t.bodies.get(0);
        assertTrue(body.contains("\"model\":\"jev-1.16.0\""));
        assertTrue(body.contains("\"state\":\"visible context\""));
        assertTrue(body.contains("is_under_attack"));
        assertFalse(body.contains("sk-test-secret"));
        assertEquals("Bearer sk-test-secret", t.headers.get(0).get("Authorization"));
        String ledgerText = Files.readString(temp.resolve("ledger.json"), StandardCharsets.UTF_8);
        assertFalse(ledgerText.contains("sk-test-secret"));
        assertFalse(ledgerText.contains("visible context"));

        JevClient.JevResponse cached = client.ask(q).join();
        assertTrue(cached.cached());
        assertEquals(r.noul(), cached.noul());
        assertEquals(1, t.bodies.size(), "identical safe Jev request must be cached");
        assertEquals(0.0015, ledger.spentUsd(Instant.now()), 1e-9);
    }

    @Test
    void missingKeyMalformedAuthAndBudgetFailuresNeverReturnActionsOrCharge() throws Exception {
        SpendLedger ledger = ledger(5.0);
        FakeTransport t = new FakeTransport();
        JevClient noKey = new JevClient(JevClient.endpoint("http://127.0.0.1:1"), JevClient.PINNED_MODEL, " ", ONE_TO_ONE, ledger, t);
        assertEquals(AiException.Kind.DISABLED, failure(() -> noKey.ask(new JevClient.JevRequest("s", JsonParser.parseString("[]"), "")).join()).kind());
        assertEquals(0, t.bodies.size());
        JevClient client = new JevClient(JevClient.endpoint("http://127.0.0.1:1"), JevClient.PINNED_MODEL, "fake-key", ONE_TO_ONE, ledger, t);
        JevClient.JevRequest q = new JevClient.JevRequest("s", JsonParser.parseString("[]"), "");
        t.responses.add(new AiTransport.Response(200, "{\"choice\":\"yes\"}", Map.of()));
        assertEquals(AiException.Kind.MALFORMED_RESPONSE, failure(() -> client.ask(q).join()).kind());
        assertEquals(0.0, ledger.spentUsd(Instant.now()), 1e-9);
        t.responses.add(new AiTransport.Response(401, "{}", Map.of()));
        AiException auth = failure(() -> client.ask(q).join());
        assertEquals(AiException.Kind.HTTP_ERROR, auth.kind());
        assertEquals(401, auth.status());
        assertEquals(0.0, ledger.spentUsd(Instant.now()), 1e-9);
        SpendLedger tiny = ledger(0.000001);
        FakeTransport noCall = new FakeTransport();
        JevClient tooExpensive = new JevClient(JevClient.endpoint("http://127.0.0.1:1"), JevClient.PINNED_MODEL, "fake-key", ONE_TO_ONE, tiny, noCall);
        assertEquals(AiException.Kind.BUDGET_EXCEEDED, failure(() -> tooExpensive.ask(q).join()).kind());
        assertEquals(0, noCall.bodies.size());
    }

    @Test
    void deepSeekParsesContentUsesShortMaxTokensNoToolsAndLedgerBeforeReturn() throws Exception {
        SpendLedger ledger = ledger(5.0);
        FakeTransport t = new FakeTransport();
        t.responses.add(new AiTransport.Response(200, "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"hello\"},\"finish_reason\":\"stop\"}],"
                + "\"usage\":{\"prompt_tokens\":1000,\"completion_tokens\":500}}", Map.of()));
        DeepSeekClient client = new DeepSeekClient(DeepSeekClient.DEFAULT_ENDPOINT, "deepseek-flash", "fake-key", ONE_TO_ONE, ledger, t);
        DeepSeekClient.DeepSeekResponse r = client.complete(List.of(new DeepSeekClient.Message("user", "say hello")), 999).join();
        assertEquals("hello", r.content());
        assertEquals("stop", r.finishReason());
        assertEquals(0.002, r.costUsd(), 1e-9);
        assertEquals(0.002, ledger.spentUsd(Instant.now()), 1e-9);
        String body = t.bodies.get(0);
        assertTrue(body.contains("\"model\":\"deepseek-flash\""));
        assertTrue(body.contains("\"max_tokens\":256"), "max tokens must be bounded short");
        assertFalse(body.contains("tools"));
        assertEquals(DeepSeekClient.DEFAULT_ENDPOINT, DeepSeekClient.DEFAULT_ENDPOINT);
        assertEquals("Bearer fake-key", t.headers.get(0).get("Authorization"));
        DeepSeekClient noKey = new DeepSeekClient(DeepSeekClient.DEFAULT_ENDPOINT, "deepseek-flash", null, ONE_TO_ONE, ledger, new FakeTransport());
        assertEquals(AiException.Kind.DISABLED, failure(() -> noKey.complete(List.of(new DeepSeekClient.Message("user", "hi")), 10).join()).kind());
        FakeTransport error = new FakeTransport();
        error.responses.add(new AiTransport.Response(500, "{}", Map.of()));
        DeepSeekClient failing = new DeepSeekClient(DeepSeekClient.DEFAULT_ENDPOINT, "deepseek-flash", "fake-key", ONE_TO_ONE, ledger, error);
        assertEquals(500, failure(() -> failing.complete(List.of(new DeepSeekClient.Message("user", "hi")), 10).join()).status());
        assertEquals(0.002, ledger.spentUsd(Instant.now()), 1e-9, "HTTP error never charges");
    }

    @Test
    void combinedLedgerCapRefusesNextMonthRolloverAndCorruptFailClosed() throws Exception {
        Instant jan = Instant.parse("2026-12-15T12:00:00Z");
        SpendLedger ledger = ledger(0.003);
        ledger.preflight("jev", 0.002, jan);
        ledger.record("jev", 0.002, jan);
        assertEquals(AiException.Kind.BUDGET_EXCEEDED, assertThrows(AiException.class, () -> ledger.preflight("deepseek", 0.0015, jan)).kind());
        ledger.preflight("deepseek", 0.001, jan);
        ledger.record("deepseek", 0.001, jan);
        assertEquals(0.003, ledger.spentUsd(jan), 1e-9);
        assertEquals(AiException.Kind.BUDGET_EXCEEDED, assertThrows(AiException.class, () -> ledger.preflight("deepseek", 0.000001, jan)).kind());
        assertEquals(0.002, ledger.state(jan).byProvider.get("jev"), 1e-9);
        assertEquals(0.001, ledger.state(jan).byProvider.get("deepseek"), 1e-9);
        SpendLedger reopened = SpendLedger.open(temp.resolve("ledger.json"), 0.003, ZoneId.of("UTC"));
        assertEquals(0.003, reopened.spentUsd(jan), 1e-9);
        Instant nextMonth = Instant.parse("2027-01-01T00:00:00Z");
        assertEquals(0.0, reopened.spentUsd(nextMonth), 1e-9);
        reopened.preflight("jev", 0.002, nextMonth);
        reopened.record("jev", 0.002, nextMonth);
        assertEquals(0.002, reopened.spentUsd(nextMonth), 1e-9);
        SpendLedger exact = SpendLedger.open(temp.resolve("exact.json"), 5.0, ZoneId.of("UTC"));
        Instant t = Instant.parse("2026-12-15T12:00:00Z");
        exact.record("jev", 5.0, t);
        assertEquals(AiException.Kind.BUDGET_EXCEEDED, assertThrows(AiException.class, () -> exact.preflight("deepseek", 0.000001, t)).kind());
        Path corrupt = temp.resolve("corrupt-ledger.json");
        Files.writeString(corrupt, "{broken", StandardCharsets.UTF_8);
        assertThrows(IllegalStateException.class, () -> SpendLedger.open(corrupt, 5.0, ZoneId.of("UTC")));
    }
}
