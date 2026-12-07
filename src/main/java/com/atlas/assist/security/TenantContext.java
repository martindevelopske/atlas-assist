package com.atlas.assist.security;

/**
 * Holds the current request's tenant. Set once by {@link BearerTokenFilter} and always
 * cleared at the end of the request, because servlet threads are reused.
 */
public final class TenantContext {

    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    static void set(String tenantId) {
        CURRENT.set(tenantId);
    }

    static void clear() {
        CURRENT.remove();
    }

    /** Fails closed: code that needs a tenant must never run without one. */
    public static String requireTenant() {
        String tenant = CURRENT.get();
        if (tenant == null) {
            throw new IllegalStateException("No tenant bound to the current request");
        }
        return tenant;
    }
}
