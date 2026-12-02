package com.alex.unijourneybackend.infrastructure.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * Enables Spring Framework's {@code @Retryable} (org.springframework.resilience.annotation).
 * <p>
 * Without this, retry annotations are plain metadata and are ignored. The retry interceptor
 * always wraps {@code @Transactional}: every attempt runs in a fresh transaction that has already
 * been rolled back when the next attempt starts.
 * <p>
 * Convention: retry only {@code DataAccessServiceException} (transient persistence failures,
 * 503). Never {@code ConcurrentUpdateException} (409): the client must reload and decide.
 */
@Configuration
@EnableResilientMethods
public class UniJourneyResilienceConfig {}
