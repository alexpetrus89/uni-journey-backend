package com.alex.unijourneybackend.infrastructure.config;

import javax.sql.DataSource;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;

/**
 * Turns on {@code @Scheduled} methods, and ShedLock for the ones marked {@code @SchedulerLock}.
 * <p>
 * With several instances every {@code @Scheduled} method runs on each of them. A job that must run
 * once (nightly clean-ups) takes a lock row in {@code public.shedlock} first; the instances that
 * don't get it skip that run. Lock times come from the database clock, so instances whose clocks
 * drift still agree.
 * <p>
 * Kept off the main class so that test slices ({@code @DataJpaTest}, {@code @WebMvcTest}) don't
 * pick it up; caching is enabled the same way by {@code UniJourneyRedisCacheConfig}.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "PT30M")
public class UniJourneySchedulingConfig {

    @Bean
    LockProvider lockProvider(DataSource dataSource) {
        return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
            .withJdbcTemplate(new JdbcTemplate(dataSource))
            .withTableName("public.shedlock")
            .usingDbTime()
            .build());
    }
}
