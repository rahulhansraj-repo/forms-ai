package com.formsai.model.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public record Session(UUID id, UUID userId, String tokenHash, Instant expiresAt, Instant createdAt) {

    public static Session start(UUID userId, String tokenHash, Duration lifetime, Instant at) {
        return new Session(UUID.randomUUID(), userId, tokenHash, at.plus(lifetime), at);
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }
}
