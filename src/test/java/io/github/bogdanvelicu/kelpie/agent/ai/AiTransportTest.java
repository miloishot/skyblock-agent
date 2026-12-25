package io.github.bogdanvelicu.kelpie.agent.ai;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiTransportTest {
    private HttpServer server;
    private String base;
    private final AtomicInteger rateHits = new AtomicInteger();
    private final AtomicInteger errorHits = new AtomicInteger();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ok", ex -> send(ex, 200, "{\"ok\":true}"));
        server.createContext("/bad", ex -> send(ex, 400, "{\"error\":\"bad\"}"));
        server.createContext("/auth", ex -> send(ex, 401, "{\"error\":\"auth\"}"));
        server.createContext("/rate", ex -> { if (rateHits.incrementAndGet() == 1) { ex.getResponseHeaders().add("Retry-After", "0"); send(ex, 429, "{}"); } else send(ex, 200, "{\"ok\":true}"); });
        server.createContext("/error", ex -> { errorHits.incrementAndGet(); send(ex, 500, "{}"); });
        server.createContext("/slow", ex -> { try { Thread.sleep(500); } catch (InterruptedException ignored) {} send(ex, 200, "{}"); });
        server.createContext("/big", ex -> send(ex, 200, "x".repeat(500)));
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() { if (server != null) server.stop(0); }

    private static void send(HttpExchange ex, int status, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, b.length);
        ex.getResponseBody().write(b);
        ex.close();
    }

    private static AiTransport client(int maxAttempts) { return AiTransport.http(Duration.ofMillis(250), 200, maxAttempts); }

    @Test
    void statusesMalformedResponsesAndBoundedOversizeAreReturnedAsTypedOutcomes() {
        AiTransport t = AiTransport.http(Duration.ofSeconds(2), 200, 2);
        try {
            String b = base;
            assertEquals(200, t.postJson(URI.create(b + "/ok"), "{}", Map.of(), true).join().status());
            assertEquals(400, t.postJson(URI.create(b + "/bad"), "{}", Map.of(), true).join().status());
            assertEquals(401, t.postJson(URI.create(b + "/auth"), "{}", Map.of(), true).join().status());
            Throwable cause = assertThrows(CompletionException.class, () -> t.postJson(URI.create(b + "/big"), "{}", Map.of(), true).join()).getCause();
            assertTrue(cause instanceof AiException);
            assertEquals(AiException.Kind.OVERSIZE, ((AiException) cause).kind());
        } finally { t.close(); }
    }

    @Test
    void retryOneBoundedAttemptFor429AndIdempotent5xxOnly() {
        AiTransport t = AiTransport.http(Duration.ofSeconds(2), 2000, 2);
        try {
            String b = base;
            assertEquals(200, t.postJson(URI.create(b + "/rate"), "{}", Map.of(), true).join().status());
            assertEquals(2, rateHits.get(), "429 retried exactly once with Retry-After");
            assertEquals(500, t.postJson(URI.create(b + "/error"), "{}", Map.of(), true).join().status());
            assertEquals(2, errorHits.get(), "idempotent 5xx one retry only");
            errorHits.set(0);
            assertEquals(500, t.postJson(URI.create(b + "/error"), "{}", Map.of(), false).join().status());
            assertEquals(1, errorHits.get(), "non-idempotent 5xx must not be retried");
        } finally { t.close(); }
    }

    @Test
    void requestTimeoutBecomesTypedTimeout() {
        AiTransport t = client(2);
        try {
            Throwable e = assertThrows(CompletionException.class, () -> t.postJson(URI.create(base + "/slow"), "{}", Map.of(), true).join()).getCause();
            assertTrue(e instanceof AiException);
            assertEquals(AiException.Kind.TIMEOUT, ((AiException) e).kind());
        } finally { t.close(); }
    }
}
