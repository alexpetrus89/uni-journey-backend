package com.alex.unijourneybackend.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.session.Session;
import org.springframework.session.data.redis.RedisSessionRepository;

class UniJourneySessionConfigTest {

    private final HashOperations<String, String, Object> hashes = mock();
    private final RedisOperations<String, Object> redis = mock();
    private RedisSessionRepository repository;

    @BeforeEach
    void repositoryOfTheApplication() {
        when(redis.<String, Object>opsForHash()).thenReturn(hashes);
        repository = new RedisSessionRepository(redis);
        new UniJourneySessionConfig().ignoreLeftoversOfDeletedSessions().customize(repository);
    }

    @Test
    void theLeftoverOfADeletedSessionIsNoSession() {
        when(hashes.entries(any())).thenReturn(Map.of("lastAccessedTime", System.currentTimeMillis()));

        assertThat(repository.findById("deleted")).isNull();
    }

    @Test
    void aWholeSessionIsRead() {
        long now = System.currentTimeMillis();
        when(hashes.entries(any())).thenReturn(Map.of(
            "creationTime", now, "lastAccessedTime", now, "maxInactiveInterval", 1800, "sessionAttr:name", "value"));

        Session session = repository.findById("open");
        assertThat(session.<String>getAttribute("name")).isEqualTo("value");
    }
}
