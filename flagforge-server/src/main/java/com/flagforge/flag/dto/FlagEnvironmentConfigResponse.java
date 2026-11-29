package com.flagforge.flag.dto;

import java.time.Instant;
import java.util.UUID;

public record FlagEnvironmentConfigResponse(
        UUID id,
        UUID flagId,
        String flagKey,
        UUID environmentId,
        String environmentKey,
        boolean enabled,
        String value,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
