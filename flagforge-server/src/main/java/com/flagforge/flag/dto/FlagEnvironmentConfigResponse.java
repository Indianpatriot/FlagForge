package com.flagforge.flag.dto;

import com.flagforge.evaluation.model.TargetingRule;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record FlagEnvironmentConfigResponse(
        UUID id,
        UUID flagId,
        String flagKey,
        UUID environmentId,
        String environmentKey,
        boolean enabled,
        String value,
        List<TargetingRule> rules,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
