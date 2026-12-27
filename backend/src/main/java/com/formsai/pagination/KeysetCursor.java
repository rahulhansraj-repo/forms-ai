package com.formsai.pagination;

import com.fasterxml.jackson.databind.JsonNode;
import com.formsai.exception.ValidationException;
import com.formsai.util.Json;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

public record KeysetCursor(Instant timestamp, UUID id) {

    private static final int MAX_ENCODED_LENGTH = 512;

    public String encode() {
        String json = "{\"t\":\"" + Json.timestamp(timestamp) + "\",\"i\":\"" + id + "\"}";
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    public static KeysetCursor decode(String encoded) {
        if (encoded == null || encoded.isEmpty()) {
            return null;
        }
        try {
            if (encoded.length() > MAX_ENCODED_LENGTH) {
                throw new IllegalArgumentException("The cursor is too long.");
            }
            JsonNode payload = Json.read(new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8));
            return new KeysetCursor(Instant.parse(payload.path("t").asText()), UUID.fromString(payload.path("i").asText()));
        } catch (RuntimeException error) {
            throw ValidationException.forField("cursor", "The pagination cursor is not valid.");
        }
    }
}
