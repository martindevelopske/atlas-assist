package com.atlas.assist.security;

import java.util.Optional;

/**
 * Maps a bearer token to a tenant. The demo uses static tokens; in production this
 * would validate a JWT from an identity provider and read the tenant claim instead.
 */
public interface TenantResolver {

    Optional<String> resolveTenant(String bearerToken);
}
