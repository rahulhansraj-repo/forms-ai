package com.formsai.service.ai.bedrock;

import com.formsai.client.bedrock.BedrockClient.BedrockException;
import com.formsai.client.bedrock.BedrockClient.FailureKind;
import com.formsai.exception.AiException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ModelFallback {

    private static final Logger log = LoggerFactory.getLogger(ModelFallback.class);
    private static final Duration UNAVAILABLE_PAUSE = Duration.ofMinutes(10);

    private final List<String> models;
    private final Map<String, Instant> pausedUntil = new ConcurrentHashMap<>();

    public ModelFallback(List<String> models) {
        if (models.isEmpty()) {
            throw new IllegalStateException("At least one Bedrock model must be configured.");
        }
        this.models = models;
    }

    String invoke(String operation, Function<String, String> attempt) {
        for (String model : candidates()) {
            try {
                return attempt.apply(model);
            } catch (BedrockException error) {
                handleFailure(operation, model, error);
            }
        }
        throw AiException.unavailable("The AI service is unavailable right now.", null, null);
    }

    private void handleFailure(String operation, String model, BedrockException error) {
        if (error.kind() == FailureKind.PERMANENT) {
            log.error("Bedrock rejected '{}' for model {}: {}", operation, model, error.getMessage());
            throw AiException.unavailable("The AI service rejected the request.", null, error);
        }
        if (error.kind() == FailureKind.MODEL_UNAVAILABLE) {
            pausedUntil.put(model, Instant.now().plus(UNAVAILABLE_PAUSE));
        }
        log.warn("Bedrock model {} failed for '{}', trying the next model: {}", model, operation, error.getMessage());
    }

    private List<String> candidates() {
        Instant now = Instant.now();
        List<String> available = models.stream()
                .filter(model -> !pausedUntil.getOrDefault(model, Instant.MIN).isAfter(now)).toList();
        return available.isEmpty() ? models : available;
    }
}
