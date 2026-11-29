package com.flagforge.audit.event;

import java.util.UUID;

public record AuditEvent(
        UUID organizationId,
        UUID projectId,
        String actorUserId,
        String action,
        String entityType,
        String entityId,
        String beforeJson,
        String afterJson
) {
}
