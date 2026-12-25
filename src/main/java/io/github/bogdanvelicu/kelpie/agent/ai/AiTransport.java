package io.github.bogdanvelicu.kelpie.agent.ai;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/** Async HTTP-JSON transport abstraction. Default implementation uses JDK HttpClient on a bounded daemon executor. */
public interface AiTransport extends AutoCloseable {
    record Response(int status, String body, Map<String, String> headers) {
        public Response {
            headers = headers == null ? Map.of() : Map.copyOf(headers);
        }
        public String header(String name) {
            for (Map.Entry<String, String> e : headers.entrySet()) if (e.getKey().equalsIgnoreCase(name)) return e.getValue();
            return "";
        }
    }

    CompletableFuture<Response> postJson(URI uri, String body, Map<String, String> headers, boolean idempotent);

    @Override default void close() { }

    static AiTransport http(Duration timeout, int maxResponseBytes, int maxAttempts) {
        return new HttpTransport(timeout, maxResponseBytes, Math.max(1, Math.min(2, maxAttempts)));
    }

    /** JDK HttpClient implementation; no redirects, bounded response bytes, bounded total attempts. */
    final class HttpTransport implements AiTransport {
        private final HttpClient client;
        private final Duration timeout;
        private final int maxBytes;
        private final int maxAttempts;
        private final ExecutorService executor;

        HttpTransport(Duration timeout, int maxBytes, int maxAttempts) {
            this.timeout = timeout;
            this.maxBytes = maxBytes;
            this.maxAttempts = maxAttempts;
            this.client = HttpClient.newBuilder().connectTimeout(timeout).followRedirects(HttpClient.Redirect.NEVER).build();
            AtomicInteger n = new AtomicInteger();
            ThreadFactory tf = r -> { Thread t = new Thread(r, "skyagent-ai-http-" + n.incrementAndGet()); t.setDaemon(true); return t; };
            this.executor = Executors.newFixedThreadPool(2, tf);
        }

        @Override public CompletableFuture<Response> postJson(URI uri, String body, Map<String, String> headers, boolean idempotent) {
            return CompletableFuture.supplyAsync(() -> sendWithRetry(uri, body, headers, idempotent), executor);
        }

        private Response sendWithRetry(URI uri, String body, Map<String, String> headers, boolean idempotent) {
            for (int attempt = 1; attempt <= maxAttempts; attempt++) {
                try {
                    HttpRequest.Builder b = HttpRequest.newBuilder(uri).timeout(timeout)
                            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
                    headers.forEach(b::header);
                    HttpResponse<InputStream> resp = client.send(b.build(), HttpResponse.BodyHandlers.ofInputStream());
                    String text;
                    try (InputStream in = resp.body()) { text = readBounded(in); }
                    Map<String, String> h = new java.util.LinkedHashMap<>();
                    resp.headers().map().forEach((k, v) -> { if (!v.isEmpty()) h.put(k, v.getFirst()); });
                    boolean retryable = resp.statusCode() == 429 || (idempotent && resp.statusCode() >= 500 && resp.statusCode() <= 599);
                    if (retryable && attempt < maxAttempts) {
                        sleepRetry(h.getOrDefault("retry-after", "0"));
                        continue;
                    }
                    return new Response(resp.statusCode(), text, h);
                } catch (HttpTimeoutException e) {
                    throw new AiException(AiException.Kind.TIMEOUT, "ai_request_timeout", e);
                } catch (AiException e) {
                    throw e;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AiException(AiException.Kind.CANCELLED, "ai_request_interrupted", e);
                } catch (IOException e) {
                    throw new AiException(AiException.Kind.NETWORK, "ai_network_error", e);
                }
            }
            throw new AiException(AiException.Kind.NETWORK, "ai_retry_exhausted");
        }

        private String readBounded(InputStream in) throws IOException {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int total = 0, n;
            while ((n = in.read(buf)) >= 0) {
                total += n;
                if (total > maxBytes) throw new AiException(AiException.Kind.OVERSIZE, "ai_response_too_large");
                out.write(buf, 0, n);
            }
            return out.toString(StandardCharsets.UTF_8);
        }

        private void sleepRetry(String value) {
            long ms = 50;
            try {
                String v = value == null ? "" : value.trim();
                if (!v.isEmpty()) {
                    if (v.matches("\\d+")) ms = Long.parseLong(v) * 1000L;
                    else ms = Math.max(0, java.time.ZonedDateTime.parse(v, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - System.currentTimeMillis());
                }
            } catch (RuntimeException ignored) {
                ms = 50;
            }
            try {
                Thread.sleep(Math.min(5000L, Math.max(0, ms)));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AiException(AiException.Kind.CANCELLED, "retry_interrupted", e);
            }
        }

        @Override public void close() { executor.shutdownNow(); }
    }
}
