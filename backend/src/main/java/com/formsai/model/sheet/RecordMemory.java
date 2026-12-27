package com.formsai.model.sheet;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record RecordMemory(UUID conversationId, UUID userId, UUID spreadsheetId, KnownRecord subject, PendingRequest pending,
                           Instant updatedAt) {

    public record KnownRecord(String tab, String column, String value, String label, int row, Map<String, String> identifiers) {
    }

    public record PendingRequest(RecordRequest request, String label, boolean verifyName) {
    }

    public static RecordMemory empty(UUID conversationId, UUID userId, UUID spreadsheetId, Instant at) {
        return new RecordMemory(conversationId, userId, spreadsheetId, null, null, at);
    }

    public RecordMemory remember(KnownRecord record, Instant at) {
        return new RecordMemory(conversationId, userId, spreadsheetId, record, null, at);
    }

    public RecordMemory awaitIdentifier(PendingRequest request, Instant at) {
        return new RecordMemory(conversationId, userId, spreadsheetId, subject, request, at);
    }
}
