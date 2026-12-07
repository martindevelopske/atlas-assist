package com.atlas.assist.security;

import com.atlas.assist.config.SecurityProperties;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Optional;

@Component
public class StaticTokenTenantResolver implements TenantResolver {

    private final List<SecurityProperties.Agent> agents;

    public StaticTokenTenantResolver(SecurityProperties properties) {
        this.agents = List.copyOf(properties.agents());
    }

    @Override
    public Optional<String> resolveTenant(String bearerToken) {
        if (bearerToken == null || bearerToken.isBlank()) {
            return Optional.empty();
        }
        byte[] presented = bearerToken.getBytes(StandardCharsets.UTF_8);
        // Constant-time comparison so response timing doesn't leak how much of a token matched.
        return agents.stream()
                .filter(agent -> MessageDigest.isEqual(presented, agent.token().getBytes(StandardCharsets.UTF_8)))
                .map(SecurityProperties.Agent::tenant)
                .findFirst();
    }
}
