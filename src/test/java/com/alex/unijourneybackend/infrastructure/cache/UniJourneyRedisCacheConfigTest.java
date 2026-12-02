package com.alex.unijourneybackend.infrastructure.cache;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.data.redis.RedisConnectionFailureException;

import com.alex.unijourneybackend.infrastructure.cache.redis.UniJourneyRedisCacheConfig;

class UniJourneyRedisCacheConfigTest {

    @Test
    void redisFailuresDoNotPropagateToTheCaller() {
        CacheErrorHandler handler = new UniJourneyRedisCacheConfig().errorHandler();
        Cache cache = mock(Cache.class);
        RedisConnectionFailureException down = new RedisConnectionFailureException("redis down");

        assertThatCode(() -> handler.handleCacheGetError(down, cache, "catalog")).doesNotThrowAnyException();
        assertThatCode(() -> handler.handleCachePutError(down, cache, "catalog", "value")).doesNotThrowAnyException();
        assertThatCode(() -> handler.handleCacheEvictError(down, cache, "catalog")).doesNotThrowAnyException();
    }
}
