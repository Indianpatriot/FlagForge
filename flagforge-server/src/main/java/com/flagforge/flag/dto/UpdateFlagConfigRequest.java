package com.flagforge.flag.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateFlagConfigRequest(
        @NotNull(message = "Enabled flag is required")
        Boolean enabled,

        @NotNull(message = "Value is required")
        String value
) {
}
