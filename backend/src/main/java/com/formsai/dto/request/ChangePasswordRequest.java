package com.formsai.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotNull @Size(max = 256) String currentPassword,
        @NotNull @Size(max = 256) String newPassword,
        @NotNull @Size(max = 256) String confirmPassword) {
}
