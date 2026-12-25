package io.github.bogdanvelicu.kelpie.agent.ai;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Typed Jev client for {@code POST /v1/systemone}. Every request is preflighted against the combined SpendLedger and
 * actual usage is recorded before the parsed response is returned. Identical safe requests (same model/state/questions/
 * image header) are served from local cache with zero transport/ledger use. No logging of keys/raw inputs exists.
 */
public final class JevClient {
    public static final String PINNED_MODEL = "jev-1.16.0";
    private static final Gson GSON = new Gson();

    public record JevRequest(String state, JsonElement questions, String imageAssetHeader) {
        public JevRequest {
            if (state == null || state.isBlank()) throw new IllegalArgumentException("state required");
            if (questions == null) throw new IllegalArgumentException("questions required");
            imageAssetHeader = imageAssetHeader == null || imageAssetHeader.isBlank() ? "" : imageAssetHeader;
        }
    }

    public record JevResponse(JsonElement choice, Double noul, Double score, JsonElement box, double inputTokens,
                              double outputTokens, double costUsd, boolean cached) {
        JevResponse cachedCopy() { return new JevResponse(choice, noul, score, box, inputTokens, outputTokens, costUsd, true); }
    }

    private final URI endpoint;
    private final String model;
    private final String apiKey;
    private final PricingTable pricing;
    private final SpendLedger ledger;
    private final AiTransport transport;
    private final ConcurrentHashMap<String, JevResponse> cache = new ConcurrentHashMap<>();

    public JevClient(URI endpoint, String model, String apiKey, PricingTable pricing, SpendLedger ledger, AiTransport transport) {
        if (endpoint == null || !"https".equalsIgnoreCase(endpoint.getScheme()) && !"http".equalsIgnoreCase(endpoint.getScheme())) throw new IllegalArgumentException("endpoint required");
        if (!PINNED_MODEL.equals(model)) throw new IllegalArgumentException("Jev model must be pinned to " + PINNED_MODEL);
        this.endpoint = endpoint; this.model = model; this.apiKey = apiKey; this.pricing = pricing; this.ledger = ledger; this.transport = transport;
    }

    public static URI endpoint(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) throw new IllegalArgumentException("Jev base URL required");
        String b = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return URI.create(b + "/v1/systemone");
    }

    public CompletableFuture<JevResponse> ask(JevRequest request) {
        if (apiKey == null || apiKey.isBlank()) return CompletableFuture.failedFuture(new AiException(AiException.Kind.DISABLED, "missing_api_key"));
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("state", request.state());
        body.add("questions", request.questions());
        if (!request.imageAssetHeader().isEmpty()) body.addProperty("image_asset", request.imageAssetHeader());
        String json = GSON.toJson(body);
        String cacheKey = model + "|" + request.state() + "|" + GSON.toJson(request.questions()) + "|" + request.imageAssetHeader();
        JevResponse hit = cache.get(cacheKey);
        if (hit != null) return CompletableFuture.completedFuture(hit.cachedCopy());
        Instant now = Instant.now();
        try {
            ledger.preflight("jev", pricing.maxCost(model, json.length(), 256), now);
        } catch (IOException e) {
            return CompletableFuture.failedFuture(new AiException(AiException.Kind.NETWORK, "ledger_io_error", e));
        } catch (AiException e) {
            return CompletableFuture.failedFuture(e);
        }
        Map<String, String> headers = new java.util.LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("Authorization", "Bearer " + apiKey);
        if (!request.imageAssetHeader().isEmpty()) headers.put("X-Jev-Image-Asset", request.imageAssetHeader());
        return transport.postJson(endpoint, json, headers, true).thenApply(resp -> {
            if (resp.status() != 200) throw new AiException(AiException.Kind.HTTP_ERROR, resp.status(), "jev_http_" + resp.status());
            try {
                JsonElement rootEl = JsonParser.parseString(resp.body());
                if (!rootEl.isJsonObject()) throw new AiException(AiException.Kind.MALFORMED_RESPONSE, "jev_response_not_object");
                JsonObject root = rootEl.getAsJsonObject();
                JsonObject usage = root.getAsJsonObject("usage");
                if (usage == null) throw new AiException(AiException.Kind.MALFORMED_RESPONSE, "jev_missing_usage");
                double in = tokenField(usage, "input_tokens", "prompt_tokens");
                double out = tokenField(usage, "output_tokens", "completion_tokens");
                Double noul = optionalDouble(root, "noul");
                Double score = optionalDouble(root, "score");
                JsonElement choice = root.get("choice");
                JsonElement box = root.get("box");
                if (choice == null && noul == null && score == null) throw new AiException(AiException.Kind.MALFORMED_RESPONSE, "jev_missing_answer_fields");
                double cost = pricing.actualCost(model, in, out);
                ledger.record("jev", cost, Instant.now());
                JevResponse parsed = new JevResponse(choice == null ? null : choice.deepCopy(), noul, score, box == null ? null : box.deepCopy(), in, out, cost, false);
                cache.put(cacheKey, parsed);
                return parsed;
            } catch (AiException e) {
                throw e;
            } catch (IOException e) {
                throw new AiException(AiException.Kind.NETWORK, "ledger_io_error", e);
            } catch (JsonParseException | IllegalStateException | NullPointerException e) {
                throw new AiException(AiException.Kind.MALFORMED_RESPONSE, "jev_malformed_response", e);
            }
        });
    }

    private static double tokenField(JsonObject usage, String primary, String fallback) {
        JsonElement e = usage.has(primary) ? usage.get(primary) : usage.get(fallback);
        if (e == null || !e.isJsonPrimitive()) throw new AiException(AiException.Kind.MALFORMED_RESPONSE, "jev_usage_missing_tokens");
        double v = e.getAsDouble();
        if (!Double.isFinite(v) || v < 0) throw new AiException(AiException.Kind.MALFORMED_RESPONSE, "jev_usage_invalid");
        return v;
    }

    private static Double optionalDouble(JsonObject root, String key) {
        JsonElement e = root.get(key);
        if (e == null || e.isJsonNull()) return null;
        if (!e.isJsonPrimitive()) throw new AiException(AiException.Kind.MALFORMED_RESPONSE, "jev_" + key + "_not_number");
        double v = e.getAsDouble();
        if (!Double.isFinite(v)) throw new AiException(AiException.Kind.MALFORMED_RESPONSE, "jev_" + key + "_invalid");
        return v;
    }

    public int cachedEntries() { return cache.size(); }
}
