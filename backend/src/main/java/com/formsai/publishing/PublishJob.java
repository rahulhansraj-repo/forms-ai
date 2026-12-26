package com.formsai.publishing;

import java.time.Instant;
import java.util.UUID;

record PublishJob(UUID id, UUID draftId, UUID versionId, Status status, Step currentStep, String error,
                  Instant createdAt, Instant updatedAt) {

    enum Status { RUNNING, SUCCEEDED, FAILED }

    enum Step {
        LOAD_DRAFT, VALIDATE_SCHEMA, LOAD_CONNECTION, ENSURE_CREDENTIALS, CREATE_FORM, ADD_ITEMS, APPLY_SETTINGS,
        RETRIEVE_FORM, VERIFY_FORM, PERSIST_RESULT, COMPLETED
    }

    static PublishJob start(UUID draftId, UUID versionId, Instant at) {
        return new PublishJob(UUID.randomUUID(), draftId, versionId, Status.RUNNING, Step.LOAD_DRAFT, null, at, at);
    }

    PublishJob advanceTo(Step step, Instant at) {
        return new PublishJob(id, draftId, versionId, status, step, error, createdAt, at);
    }

    PublishJob succeed(Instant at) {
        return new PublishJob(id, draftId, versionId, Status.SUCCEEDED, Step.COMPLETED, null, createdAt, at);
    }

    PublishJob fail(String reason, Instant at) {
        return new PublishJob(id, draftId, versionId, Status.FAILED, currentStep, reason, createdAt, at);
    }
}
