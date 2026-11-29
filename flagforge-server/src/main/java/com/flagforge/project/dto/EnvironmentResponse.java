package com.flagforge.project.dto;

import java.time.Instant;
import java.util.UUID;

public record EnvironmentResponse(
        UUID id,
        UUID projectId,
        UUID organizationId,
        String name,
        String key,
        String apiKeyPrefix,
        String apiKeyPlaintext, // Populated ONLY on creation or rotation response, null on standard GET
        Instant createdAt,
        Instant updatedAt
) {
    public static EnvironmentResponse withPlaintext(EnvironmentResponse response, String plaintext) {
        return new EnvironmentResponse(
                response.id(),
                response.projectId(),
                response.organizationId(),
                response.name(),
                response.key(),
                response.apiKeyPrefix(),
                plaintext,
                response.createdAt(),
                response.updatedAt()
        );
    }
}
