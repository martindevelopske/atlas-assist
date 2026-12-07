package com.atlas.assist.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/** Predefined agent bearer tokens, each mapped to one tenant. */
@Validated
@ConfigurationProperties(prefix = "atlas.security")
public record SecurityProperties(@NotEmpty List<@Valid Agent> agents) {

    public record Agent(@NotBlank String tenant, @NotBlank String token) {
    }
}
