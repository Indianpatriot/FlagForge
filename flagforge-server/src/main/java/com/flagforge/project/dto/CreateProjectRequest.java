package com.flagforge.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateProjectRequest(
        @NotBlank(message = "Project name is required")
        @Size(max = 100, message = "Project name cannot exceed 100 characters")
        String name,

        @NotBlank(message = "Project key is required")
        @Pattern(regexp = "^[a-z0-9-]+$", message = "Project key must be lowercase alphanumeric and hyphens only")
        @Size(min = 2, max = 50, message = "Project key must be between 2 and 50 characters")
        String key,

        String description
) {
}
