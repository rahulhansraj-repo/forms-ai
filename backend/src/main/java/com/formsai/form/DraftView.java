package com.formsai.form;

import com.formsai.publishing.PublicationView;
import java.time.Instant;
import java.util.UUID;

public record DraftView(UUID id, UUID conversationId, String title, FormDraft.Status status, VersionView currentVersion,
                        PublicationView publication, Instant updatedAt) {

    public record VersionSummary(UUID id, int versionNumber, FormVersion.Source source, Instant createdAt) {

        static VersionSummary of(FormVersion version) {
            return new VersionSummary(version.id(), version.versionNumber(), version.source(), version.createdAt());
        }
    }

    public record VersionView(UUID id, int versionNumber, FormVersion.Source source, Instant createdAt, UUID draftId,
                              FormSchema schema) {

        static VersionView of(FormVersion version) {
            return new VersionView(version.id(), version.versionNumber(), version.source(), version.createdAt(),
                    version.draftId(), version.schema());
        }
    }
}
