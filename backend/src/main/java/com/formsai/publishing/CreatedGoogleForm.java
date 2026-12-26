package com.formsai.publishing;

import java.time.Instant;
import java.util.UUID;

record CreatedGoogleForm(UUID id, UUID draftId, UUID versionId, String googleFormId, String responderUrl, String editUrl,
                         Status status, Instant createdAt, Instant updatedAt) {

    enum Status { CREATING, CREATED }

    static CreatedGoogleForm begin(UUID draftId, UUID versionId, String googleFormId, Instant at) {
        return new CreatedGoogleForm(UUID.randomUUID(), draftId, versionId, googleFormId, null, null, Status.CREATING, at, at);
    }

    boolean isComplete() {
        return status == Status.CREATED;
    }

    CreatedGoogleForm complete(String newResponderUrl, String newEditUrl, Instant at) {
        return new CreatedGoogleForm(id, draftId, versionId, googleFormId, newResponderUrl, newEditUrl, Status.CREATED, createdAt, at);
    }
}
