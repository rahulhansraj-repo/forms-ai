package com.formsai.model.chat;

import java.time.Instant;
import java.util.UUID;

public record Message(UUID id, UUID conversationId, Role role, String content, ChatIntent intent,
                      PublishedForm publishedForm, UUID sheetActionId, Instant createdAt) {

    public static final int MAX_LENGTH = 8000;

    public enum Role { USER, ASSISTANT }

    public record PublishedForm(UUID createdFormId, String title, int versionNumber, String responderUrl, String editUrl) {
    }

    public static Message fromUser(UUID conversationId, String content, Instant at) {
        return new Message(UUID.randomUUID(), conversationId, Role.USER, content, null, null, null, at);
    }

    public static Message fromAssistant(UUID conversationId, String content, ChatIntent intent, UUID sheetActionId, Instant at) {
        return new Message(UUID.randomUUID(), conversationId, Role.ASSISTANT, content, intent, null, sheetActionId, at);
    }

    public static Message notice(UUID conversationId, String content, PublishedForm publishedForm, UUID sheetActionId, Instant at) {
        return new Message(UUID.randomUUID(), conversationId, Role.ASSISTANT, content, null, publishedForm, sheetActionId, at);
    }

    public Message classify(ChatIntent newIntent) {
        return new Message(id, conversationId, role, content, newIntent, publishedForm, sheetActionId, createdAt);
    }
}
