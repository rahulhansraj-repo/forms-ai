package com.formsai.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SignUpRequest(
        @NotNull @Size(max = 200) String firstName,
        @NotNull @Size(max = 200) String lastName,
        @NotNull @Size(max = 320) String email,
        @NotNull @Size(max = 256) String password,
        @NotNull @Size(max = 256) String confirmPassword) {
}
