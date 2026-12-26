package com.formsai.chat;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;

public final class ConversationView {

    public record Summary(UUID id, String title, Instant updatedAt) {

        static Summary of(Conversation conversation) {
            return new Summary(conversation.id(), conversation.title(), conversation.updatedAt());
        }
    }

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record Detail(UUID id, String title, Instant updatedAt, Instant createdAt, UUID activeDraftId) {
    }

    private ConversationView() {
    }
}
