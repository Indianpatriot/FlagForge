package com.flagforge.common.tenant;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.context.annotation.Configuration;

import java.util.UUID;

/**
 * Resolves the active tenant identifier for Hibernate @TenantId annotations.
 * Delegates to the ThreadLocal-backed TenantContext.
 */
@Configuration
public class HibernateTenantIdentifierResolver implements CurrentTenantIdentifierResolver<UUID> {

    private static final UUID DEFAULT_TENANT_ID = new UUID(0L, 0L);

    @Override
    public UUID resolveCurrentTenantIdentifier() {
        UUID currentTenant = TenantContext.getCurrentTenant();
        return currentTenant != null ? currentTenant : DEFAULT_TENANT_ID;
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return true;
    }
}
