package com.alex.unijourneybackend.infrastructure.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Turns on {@code @Scheduled} methods.
 * <p>
 * Kept off the main class so that test slices ({@code @DataJpaTest}, {@code @WebMvcTest}) don't
 * pick it up; caching is enabled the same way by {@code UniJourneyRedisCacheConfig}.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class UniJourneySchedulingConfig {
}
