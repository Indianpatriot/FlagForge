package com.flagforge.audit.dto;

import java.time.Instant;
import java.util.UUID;

public record AuditLogResponse(
        UUID id,
        UUID organizationId,
        UUID projectId,
        String actorUserId,
        String action,
        String entityType,
        String entityId,
        String beforeJson,
        String afterJson,
        Instant createdAt
) {
}
