package com.formsai.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LogInRequest(@NotNull @Size(max = 320) String email, @NotNull @Size(max = 256) String password) {
}
