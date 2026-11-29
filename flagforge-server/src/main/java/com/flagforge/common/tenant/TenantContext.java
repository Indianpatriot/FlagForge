package com.flagforge.common.tenant;

import java.util.UUID;

/**
 * Holds the current organization/tenant UUID for the executing thread.
 * Backed by ThreadLocal. Must ALWAYS be cleaned up via clear() in a finally block.
 */
public final class TenantContext {

    private static final ThreadLocal<UUID> CURRENT_TENANT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void setCurrentTenant(UUID tenantId) {
        CURRENT_TENANT.set(tenantId);
    }

    public static UUID getCurrentTenant() {
        return CURRENT_TENANT.get();
    }

    public static void clear() {
        CURRENT_TENANT.remove();
    }
}
