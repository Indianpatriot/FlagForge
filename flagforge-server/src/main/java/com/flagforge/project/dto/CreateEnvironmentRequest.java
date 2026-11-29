package com.flagforge.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateEnvironmentRequest(
        @NotBlank(message = "Environment name is required")
        @Size(max = 50, message = "Environment name cannot exceed 50 characters")
        String name,

        @NotBlank(message = "Environment key is required")
        @Pattern(regexp = "^[a-z0-9-]+$", message = "Environment key must be lowercase alphanumeric and hyphens only")
        @Size(min = 2, max = 50, message = "Environment key must be between 2 and 50 characters")
        String key
) {
}
