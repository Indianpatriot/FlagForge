package com.flagforge.project.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProjectResponse(
        UUID id,
        UUID organizationId,
        String name,
        String key,
        String description,
        Instant createdAt,
        Instant updatedAt,
        List<EnvironmentResponse> environments
) {
}
