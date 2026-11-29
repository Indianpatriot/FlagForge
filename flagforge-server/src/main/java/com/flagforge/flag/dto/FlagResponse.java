package com.flagforge.flag.dto;

import com.flagforge.flag.domain.FlagType;

import java.time.Instant;
import java.util.UUID;

public record FlagResponse(
        UUID id,
        UUID projectId,
        UUID organizationId,
        String key,
        String name,
        String description,
        FlagType type,
        Instant createdAt,
        Instant updatedAt
) {
}
