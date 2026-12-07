package com.atlas.assist.security;

import com.atlas.assist.config.SecurityProperties;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StaticTokenTenantResolverTest {

    private final StaticTokenTenantResolver resolver = new StaticTokenTenantResolver(new SecurityProperties(List.of(
            new SecurityProperties.Agent("tenant-ke", "token-ke"),
            new SecurityProperties.Agent("tenant-ug", "token-ug"))));

    @Test
    void mapsEachTokenToItsTenant() {
        assertThat(resolver.resolveTenant("token-ke")).contains("tenant-ke");
        assertThat(resolver.resolveTenant("token-ug")).contains("tenant-ug");
    }

    @Test
    void rejectsUnknownBlankAndNullTokens() {
        assertThat(resolver.resolveTenant("token-xx")).isEmpty();
        assertThat(resolver.resolveTenant("token-ke-extra")).isEmpty();
        assertThat(resolver.resolveTenant("")).isEmpty();
        assertThat(resolver.resolveTenant(null)).isEmpty();
    }
}
