package com.formsai.model.form;

import java.time.Instant;
import java.util.UUID;

public record FormDraft(UUID id, UUID userId, UUID conversationId, String title, UUID currentVersionId, Status status,
                        Instant createdAt, Instant updatedAt) {

    public enum Status { DRAFT, PUBLISHED }

    public static FormDraft open(UUID userId, UUID conversationId, String title, Instant at) {
        return new FormDraft(UUID.randomUUID(), userId, conversationId, title, null, Status.DRAFT, at, at);
    }

    public boolean isOwnedBy(UUID candidate) {
        return userId.equals(candidate);
    }

    public boolean isCurrentVersion(UUID versionId) {
        return versionId.equals(currentVersionId);
    }

    public FormDraft adoptVersion(FormVersion version, Instant at) {
        return new FormDraft(id, userId, conversationId, version.schema().title(), version.id(), status, createdAt, at);
    }

    public FormDraft markPublished(Instant at) {
        return new FormDraft(id, userId, conversationId, title, currentVersionId, Status.PUBLISHED, createdAt, at);
    }
}
