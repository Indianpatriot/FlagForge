package com.flagforge.flag.dto;

import com.flagforge.evaluation.model.TargetingRule;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record UpdateFlagConfigRequest(
        @NotNull(message = "Enabled flag is required")
        Boolean enabled,

        @NotNull(message = "Value is required")
        String value,

        List<TargetingRule> rules
) {
    public UpdateFlagConfigRequest(Boolean enabled, String value) {
        this(enabled, value, List.of());
    }
}
