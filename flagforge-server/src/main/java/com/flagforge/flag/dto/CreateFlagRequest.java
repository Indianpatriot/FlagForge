package com.flagforge.flag.dto;

import com.flagforge.flag.domain.FlagType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateFlagRequest(
        @NotBlank(message = "Flag key is required")
        @Pattern(regexp = "^[a-z0-9-]+$", message = "Flag key must be lowercase alphanumeric and hyphens only")
        @Size(min = 2, max = 100, message = "Flag key must be between 2 and 100 characters")
        String key,

        @NotBlank(message = "Flag name is required")
        @Size(max = 100, message = "Flag name cannot exceed 100 characters")
        String name,

        String description,

        @NotNull(message = "Flag type is required")
        FlagType type
) {
}
