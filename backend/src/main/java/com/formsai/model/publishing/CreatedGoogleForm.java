package com.formsai.model.publishing;

import java.time.Instant;
import java.util.UUID;

public record CreatedGoogleForm(UUID id, UUID draftId, UUID versionId, String googleFormId, String responderUrl, String editUrl,
                                Status status, Instant createdAt, Instant updatedAt) {

    public enum Status { CREATING, CREATED }

    public static CreatedGoogleForm begin(UUID draftId, UUID versionId, String googleFormId, Instant at) {
        return new CreatedGoogleForm(UUID.randomUUID(), draftId, versionId, googleFormId, null, null, Status.CREATING, at, at);
    }

    public boolean isComplete() {
        return status == Status.CREATED;
    }

    public CreatedGoogleForm complete(String newResponderUrl, String newEditUrl, Instant at) {
        return new CreatedGoogleForm(id, draftId, versionId, googleFormId, newResponderUrl, newEditUrl, Status.CREATED, createdAt, at);
    }
}
