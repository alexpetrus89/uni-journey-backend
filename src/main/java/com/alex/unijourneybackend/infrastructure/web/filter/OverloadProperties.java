package com.alex.unijourneybackend.infrastructure.web.filter;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Positive;

/**
 * How many requests the backend works on at the same time ({@link OverloadFilter}).
 *
 * @param maxConcurrentRequests every request, sign-ins included
 * @param maxConcurrentSignIns sign-ins alone: each costs as much CPU as many reads (BCrypt)
 */
@Validated
@ConfigurationProperties(prefix = "app.overload")
public record OverloadProperties(@Positive int maxConcurrentRequests, @Positive int maxConcurrentSignIns) {}
