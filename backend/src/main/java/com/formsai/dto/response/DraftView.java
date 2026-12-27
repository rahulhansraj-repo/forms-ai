package com.formsai.dto.response;

import com.formsai.model.form.FormDraft;
import com.formsai.model.form.FormSchema;
import com.formsai.model.form.FormVersion;
import java.time.Instant;
import java.util.UUID;

public record DraftView(UUID id, UUID conversationId, String title, FormDraft.Status status, VersionView currentVersion,
                        PublicationView publication, Instant updatedAt) {

    public record VersionSummary(UUID id, int versionNumber, FormVersion.Source source, Instant createdAt) {

        public static VersionSummary of(FormVersion version) {
            return new VersionSummary(version.id(), version.versionNumber(), version.source(), version.createdAt());
        }
    }

    public record VersionView(UUID id, int versionNumber, FormVersion.Source source, Instant createdAt, UUID draftId,
                              FormSchema schema) {

        public static VersionView of(FormVersion version) {
            return new VersionView(version.id(), version.versionNumber(), version.source(), version.createdAt(),
                    version.draftId(), version.schema());
        }
    }
}
