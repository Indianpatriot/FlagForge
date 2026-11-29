package com.flagforge.flag.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateFlagRequest(
        @NotBlank(message = "Flag name is required")
        @Size(max = 100, message = "Flag name cannot exceed 100 characters")
        String name,

        String description
) {
}
