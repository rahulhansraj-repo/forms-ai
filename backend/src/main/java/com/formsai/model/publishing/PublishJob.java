package com.formsai.model.publishing;

import java.time.Instant;
import java.util.UUID;

public record PublishJob(UUID id, UUID draftId, UUID versionId, Status status, Step currentStep, String error,
                         Instant createdAt, Instant updatedAt) {

    public enum Status { RUNNING, SUCCEEDED, FAILED }

    public enum Step {
        LOAD_DRAFT, VALIDATE_SCHEMA, LOAD_CONNECTION, ENSURE_CREDENTIALS, CREATE_FORM, ADD_ITEMS, APPLY_SETTINGS,
        RETRIEVE_FORM, VERIFY_FORM, PERSIST_RESULT, COMPLETED
    }

    public static PublishJob start(UUID draftId, UUID versionId, Instant at) {
        return new PublishJob(UUID.randomUUID(), draftId, versionId, Status.RUNNING, Step.LOAD_DRAFT, null, at, at);
    }

    public PublishJob advanceTo(Step step, Instant at) {
        return new PublishJob(id, draftId, versionId, status, step, error, createdAt, at);
    }

    public PublishJob succeed(Instant at) {
        return new PublishJob(id, draftId, versionId, Status.SUCCEEDED, Step.COMPLETED, null, createdAt, at);
    }

    public PublishJob fail(String reason, Instant at) {
        return new PublishJob(id, draftId, versionId, Status.FAILED, currentStep, reason, createdAt, at);
    }
}
