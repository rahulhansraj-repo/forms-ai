package com.formsai.dto.response;

import com.formsai.model.publishing.CreatedGoogleForm;
import com.formsai.model.publishing.PublishJob;
import java.time.Instant;
import java.util.UUID;

public record PublicationView(UUID jobId, PublishJob.Status status, PublishJob.Step currentStep, UUID versionId, String error,
                              String googleFormId, String responderUrl, String editUrl, Instant updatedAt) {

    public static PublicationView of(PublishJob job, CreatedGoogleForm form) {
        CreatedGoogleForm completed = form != null && form.isComplete() ? form : null;
        return new PublicationView(job.id(), job.status(), job.currentStep(), job.versionId(), job.error(),
                completed == null ? null : completed.googleFormId(),
                completed == null ? null : completed.responderUrl(),
                completed == null ? null : completed.editUrl(),
                job.updatedAt());
    }
}
