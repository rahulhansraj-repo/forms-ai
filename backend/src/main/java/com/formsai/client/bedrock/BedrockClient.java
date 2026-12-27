package com.formsai.client.bedrock;

import com.fasterxml.jackson.databind.JsonNode;
import com.formsai.client.HttpJsonClient;
import com.formsai.client.HttpJsonClient.Response;
import com.formsai.exception.AppException;
import com.formsai.util.Text;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class BedrockClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(90);
    private static final Set<Integer> RETRYABLE_STATUSES = Set.of(408, 429, 500, 502, 503, 504);
    private static final Set<String> MODEL_UNAVAILABLE_CODES = Set.of("not_found_error", "model_not_found");

    public record Prompt(String system, String message, int maxTokens, ResponseFormat format) {
    }

    public record ResponseFormat(String name, JsonNode schema) {
    }

    public enum FailureKind { MODEL_UNAVAILABLE, RETRYABLE, PERMANENT }

    public static final class BedrockException extends RuntimeException {

        private final FailureKind kind;

        private BedrockException(FailureKind kind, int status, String reason) {
            super("status " + status + ", reason " + reason);
            this.kind = kind;
        }

        public FailureKind kind() {
            return kind;
        }
    }

    private final HttpJsonClient http;
    private final String apiKey;
    private final String url;

    public BedrockClient(HttpJsonClient http, String apiKey, String region) {
        this.http = http;
        this.apiKey = apiKey;
        this.url = "https://bedrock-mantle." + region + ".api.aws/v1/chat/completions";
    }

    public String generate(String model, Prompt prompt) {
        Response response;
        try {
            response = http.sendJson("POST", url, apiKey, body(model, prompt), TIMEOUT);
        } catch (AppException unreachable) {
            throw new BedrockException(FailureKind.RETRYABLE, 0, "NETWORK_ERROR");
        }
        if (response.status() != 200) {
            throw failure(response);
        }
        return answer(response.body());
    }

    private static Map<String, Object> body(String model, Prompt prompt) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", List.of(
                Map.of("role", "system", "content", prompt.system()),
                Map.of("role", "user", "content", prompt.message())));
        body.put("temperature", 0.2);
        body.put("max_tokens", prompt.maxTokens());
        if (prompt.format() != null) {
            body.put("response_format", Map.of("type", "json_schema", "json_schema", prompt.format()));
        }
        return body;
    }

    private static BedrockException failure(Response response) {
        JsonNode error = response.body().path("error");
        String reason = error.path("code").isTextual() ? error.path("code").asText() : error.path("type").asText("UNKNOWN");
        FailureKind kind = FailureKind.PERMANENT;
        if (response.status() == 404 || MODEL_UNAVAILABLE_CODES.contains(reason)) {
            kind = FailureKind.MODEL_UNAVAILABLE;
        } else if (RETRYABLE_STATUSES.contains(response.status())) {
            kind = FailureKind.RETRYABLE;
        }
        return new BedrockException(kind, response.status(), reason);
    }

    private static String answer(JsonNode body) {
        JsonNode choice = body.path("choices").path(0);
        String finishReason = choice.path("finish_reason").asText("RESPONSE");
        if (finishReason.equals("content_filter")) {
            throw new BedrockException(FailureKind.PERMANENT, 200, "BLOCKED_CONTENT_FILTER");
        }
        JsonNode content = choice.path("message").path("content");
        if (!content.isTextual() || Text.trim(content.asText()).isEmpty()) {
            throw new BedrockException(FailureKind.RETRYABLE, 200, "EMPTY_" + Text.upper(finishReason));
        }
        return content.asText();
    }
}
