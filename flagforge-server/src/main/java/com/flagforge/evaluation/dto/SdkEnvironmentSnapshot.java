package com.flagforge.evaluation.dto;

import com.flagforge.evaluation.model.TargetingRule;
import com.flagforge.flag.domain.FlagType;

import java.util.List;
import java.util.Map;

public record SdkEnvironmentSnapshot(
        String environmentKey,
        long version,
        Map<String, SdkFlagConfig> flags
) {
    public record SdkFlagConfig(
            String key,
            FlagType type,
            boolean enabled,
            String defaultValue,
            List<TargetingRule> rules
    ) {}
}
