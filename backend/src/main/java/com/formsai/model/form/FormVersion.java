package com.formsai.model.form;

import java.time.Instant;
import java.util.UUID;

public record FormVersion(UUID id, UUID draftId, int versionNumber, FormSchema schema, Source source, Instant createdAt) {

    public enum Source { AI, MANUAL, IMPORT, REGENERATION, SUGGESTION_ACCEPTANCE }
}
