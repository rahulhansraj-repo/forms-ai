package com.formsai.model.chat;

import java.time.Instant;
import java.util.UUID;

public record Conversation(UUID id, UUID userId, String title, Instant createdAt, Instant updatedAt) {

    public static Conversation start(UUID userId, String title, Instant at) {
        return new Conversation(UUID.randomUUID(), userId, title, at, at);
    }

    public Conversation retitle(String newTitle, Instant at) {
        return new Conversation(id, userId, newTitle, createdAt, at);
    }

    public Conversation touch(Instant at) {
        return new Conversation(id, userId, title, createdAt, at);
    }
}
