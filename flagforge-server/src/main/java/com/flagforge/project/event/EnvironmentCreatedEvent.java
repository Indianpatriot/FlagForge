package com.flagforge.project.event;

import java.util.UUID;

public record EnvironmentCreatedEvent(UUID projectId, UUID environmentId, UUID organizationId) {
}
