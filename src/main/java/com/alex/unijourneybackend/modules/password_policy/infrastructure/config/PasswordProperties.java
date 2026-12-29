package com.alex.unijourneybackend.modules.password_policy.infrastructure.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

/** password-policy.yml. */
@ConfigurationProperties(prefix = "password")
public record PasswordProperties(int minLength, int maxLength, Resource blacklist, List<String> contextWords) {}
