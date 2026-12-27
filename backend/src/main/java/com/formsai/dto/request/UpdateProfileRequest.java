package com.formsai.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(@NotNull @Size(max = 200) String firstName, @NotNull @Size(max = 200) String lastName) {
}
