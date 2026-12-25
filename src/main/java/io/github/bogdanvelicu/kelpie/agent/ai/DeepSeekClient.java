package io.github.bogdanvelicu.kelpie.agent.ai;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Typed DeepSeek chat completions client: short max tokens, no tools, fixed endpoint, budget preflight and use ledger. */
public final class DeepSeekClient {
    public static final URI DEFAULT_ENDPOINT = URI.create("https://api.deepseek.com/chat/completions");
    private static final Gson GSON = new Gson();
    public record Message(String role, String content) {
        public Message {
            if (role == null || !role.matches("system|user|assistant")) throw new IllegalArgumentException("invalid message role");
            if (content == null || content.isBlank()) throw new IllegalArgumentException("message content required");
        }
    }
    public record DeepSeekResponse(String content, String finishReason, double inputTokens, double outputTokens,
                                   double costUsd) {
    }
    private final URI endpoint; private final String model; private final String apiKey; private final PricingTable pricing;
    private final SpendLedger ledger; private final AiTransport transport;

    public DeepSeekClient(URI endpoint, String model, String apiKey, PricingTable pricing, SpendLedger ledger, AiTransport transport) {
        if (endpoint == null || !"https".equalsIgnoreCase(endpoint.getScheme()) && !"http".equalsIgnoreCase(endpoint.getScheme())) throw new IllegalArgumentException("endpoint required");
        if (model == null || !model.matches("[A-Za-z0-9._-]+")) throw new IllegalArgumentException("invalid model");
        this.endpoint = endpoint; this.model = model; this.apiKey = apiKey; this.pricing = pricing; this.ledger = ledger; this.transport = transport;
    }

    public CompletableFuture<DeepSeekResponse> complete(List<Message> messages, int maxTokens) {
        if (apiKey == null || apiKey.isBlank()) return CompletableFuture.failedFuture(new AiException(AiException.Kind.DISABLED, "missing_api_key"));
        if (messages == null || messages.isEmpty()) return CompletableFuture.failedFuture(new AiException(AiException.Kind.DISABLED, "messages_required"));
        int maxOut = Math.clamp(maxTokens <= 0 ? 128 : maxTokens, 1, 256);
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        JsonArray arr = new JsonArray();
        for (Message m : messages) { JsonObject o = new JsonObject(); o.addProperty("role", m.role()); o.addProperty("content", m.content()); arr.add(o); }
        body.add("messages", arr);
        body.addProperty("max_tokens", maxOut);
        body.addProperty("stream", false);
        String json = GSON.toJson(body);
        try {
            ledger.preflight("deepseek", pricing.maxCost(model, json.length(), maxOut), Instant.now());
        } catch (IOException e) {
            return CompletableFuture.failedFuture(new AiException(AiException.Kind.NETWORK, "ledger_io_error", e));
        } catch (AiException e) {
            return CompletableFuture.failedFuture(e);
        }
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("Authorization", "Bearer " + apiKey);
        return transport.postJson(endpoint, json, headers, false).thenApply(resp -> {
            if (resp.status() != 200) throw new AiException(AiException.Kind.HTTP_ERROR, resp.status(), "deepseek_http_" + resp.status());
            try {
                JsonElement rootEl = JsonParser.parseString(resp.body());
                if (!rootEl.isJsonObject()) throw new AiException(AiException.Kind.MALFORMED_RESPONSE, "deepseek_not_object");
                JsonObject root = rootEl.getAsJsonObject();
                JsonArray choices = root.getAsJsonArray("choices");
                if (choices == null || choices.isEmpty()) throw new AiException(AiException.Kind.MALFORMED_RESPONSE, "deepseek_missing_choices");
                JsonObject first = choices.get(0).getAsJsonObject();
                JsonObject msg = first.getAsJsonObject("message");
                if (msg == null || !msg.has("content") || !msg.get("content").isJsonPrimitive()) throw new AiException(AiException.Kind.MALFORMED_RESPONSE, "deepseek_missing_content");
                String content = msg.get("content").getAsString();
                JsonObject usage = root.getAsJsonObject("usage");
                if (usage == null) throw new AiException(AiException.Kind.MALFORMED_RESPONSE, "deepseek_missing_usage");
                double in = token(usage, "prompt_tokens"), out = token(usage, "completion_tokens");
                double cost = pricing.actualCost(model, in, out);
                ledger.record("deepseek", cost, Instant.now());
                String finish = first.has("finish_reason") && first.get("finish_reason").isJsonPrimitive() ? first.get("finish_reason").getAsString() : "";
                return new DeepSeekResponse(content, finish, in, out, cost);
            } catch (AiException e) { throw e; }
            catch (IOException e) { throw new AiException(AiException.Kind.NETWORK, "ledger_io_error", e); }
            catch (JsonParseException | IllegalStateException | NullPointerException | UnsupportedOperationException e) {
                throw new AiException(AiException.Kind.MALFORMED_RESPONSE, "deepseek_malformed_response", e);
            }
        });
    }

    private static double token(JsonObject usage, String key) {
        JsonElement e = usage.get(key);
        if (e == null || !e.isJsonPrimitive()) throw new AiException(AiException.Kind.MALFORMED_RESPONSE, "deepseek_usage_missing");
        double v = e.getAsDouble();
        if (!Double.isFinite(v) || v < 0) throw new AiException(AiException.Kind.MALFORMED_RESPONSE, "deepseek_usage_invalid");
        return v;
    }
}
