package com.alex.unijourneybackend.auth.infrastructure.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "unijourney.security.proxy")
public record TrustedProxyProperties(
    @DefaultValue("false") boolean enabled,
    @DefaultValue({}) List<String> trustedCidrs
) { }
