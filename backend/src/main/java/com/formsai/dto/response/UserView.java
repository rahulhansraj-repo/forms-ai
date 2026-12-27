package com.formsai.dto.response;

import java.time.Instant;
import java.util.UUID;

public record UserView(UUID id, String firstName, String lastName, String email, Instant createdAt) {
}
