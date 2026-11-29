package com.flagforge.common.cache;

import java.util.UUID;

public record EnvironmentConfigChangedEvent(UUID environmentId, UUID projectId, UUID organizationId) {
}
