package com.alex.unijourneybackend.infrastructure.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.session.config.SessionRepositoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.data.redis.RedisSessionMapper;
import org.springframework.session.data.redis.RedisSessionRepository;

/**
 * HTTP sessions in Redis: what is left of a deleted session counts as no session.
 * <p>
 * Every request writes its last access time when it ends. One that ends just after a sign-out
 * (pages load several things at once) writes it again under the key deleted a moment earlier: a
 * hash with that field only, which Spring Session refuses with an exception. The sign-out itself
 * would fail with it, though the session is gone. The leftover holds no identity and expires alone.
 */
@Configuration
public class UniJourneySessionConfig {

    private static final Logger log = LoggerFactory.getLogger(UniJourneySessionConfig.class);

    @Bean
    SessionRepositoryCustomizer<RedisSessionRepository> ignoreLeftoversOfDeletedSessions() {
        RedisSessionMapper mapper = new RedisSessionMapper();
        return repository -> repository.setRedisSessionMapper((id, entries) -> {
            try {
                return mapper.apply(id, entries);
            } catch (IllegalStateException e) {
                log.debug("Leftover of a deleted session ignored: {}", e.getMessage());
                return null;
            }
        });
    }
}
