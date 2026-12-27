package com.formsai.dto.request;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record PublishRequest(@NotNull UUID draftId, @NotNull UUID versionId) {
}
