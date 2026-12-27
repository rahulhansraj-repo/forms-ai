package com.formsai.dto.request;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateVersionRequest(@NotNull UUID baseVersionId, JsonNode operations, UUID restoreVersionId) {
}
