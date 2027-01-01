package com.alex.unijourneybackend.infrastructure.cache.redis;


import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.interceptor.LoggingCacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.BatchStrategies;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import com.alex.unijourneybackend.modules.degree_course.application.query.catalog.DegreeCourseCatalog;
import com.alex.unijourneybackend.modules.degree_course.application.query.catalog.GetDegreeCourseCatalogHandler;
import com.alex.unijourneybackend.modules.institution.application.api.InstitutionProfile;
import com.alex.unijourneybackend.modules.institution.application.service.InstitutionAdministration;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.PropertyAccessor;

@Configuration
@EnableCaching
public class UniJourneyRedisCacheConfig implements CachingConfigurer {

    /**
     * The cache is an optimisation, never a dependency: if Redis is down or an entry cannot be
     * deserialized, the error is logged and the method runs against the database instead of
     * failing the request.
     */
    @Override
    public CacheErrorHandler errorHandler() {
        return new LoggingCacheErrorHandler(false);
    }


    /**
     * Redis CacheManager:
     * - values as JSON (readable with redis-cli)
     * - keys under unijourney:cache:, TTL per cache
     * - no null values (disableCachingNullValues)
     */
    @Bean
    CacheManager cacheManager(RedisConnectionFactory redisConnectionFactory) {

        // keys: plain strings
        StringRedisSerializer keySerializer = new StringRedisSerializer();

        // values: JSON (Jackson 3)
        GenericJacksonJsonRedisSerializer valueSerializer = GenericJacksonJsonRedisSerializer.builder()
            .customize(builder -> builder
                .changeDefaultPropertyInclusion(incl -> incl.withValueInclusion(JsonInclude.Include.NON_NULL))
                .changeDefaultVisibility(vc -> vc.withVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY)))
            .build();

        // defaults for every cache
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration
            .defaultCacheConfig()
            .entryTtl(Objects.requireNonNull(Duration.ofMinutes(10))) // default TTL: 10 minutes
            .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(keySerializer))
            .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(valueSerializer))
            // every key under unijourney: — the only keys the backend's Redis ACL user may touch
            .prefixCacheNameWith("unijourney:cache:")
            .disableCachingNullValues();

        // per-cache settings
        Map<String, RedisCacheConfiguration> cacheConfigs = new HashMap<>();
        // Degree-course catalog: 30 minutes, typed serializer (no "@class" in the JSON, so
        // renaming/moving the class does not break entries already cached after a redeploy).
        cacheConfigs
            .put(GetDegreeCourseCatalogHandler.CACHE_NAME, defaultConfig
            .entryTtl(Objects.requireNonNull(Duration.ofMinutes(30)))
            .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(new JacksonJsonRedisSerializer<>(DegreeCourseCatalog.class))));

        // Profile of the university: evicted when it changes. The short life covers a read that started before the change and
        // was stored after it.
        cacheConfigs
            .put(InstitutionAdministration.CACHE_NAME, defaultConfig
            .entryTtl(Objects.requireNonNull(Duration.ofMinutes(5)))
            .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(new JacksonJsonRedisSerializer<>(InstitutionProfile.class))));

        // Clearing a cache walks its keys with SCAN: KEYS blocks Redis and the ACL forbids it.
        RedisCacheWriter writer = RedisCacheWriter.nonLockingRedisCacheWriter(
            Objects.requireNonNull(redisConnectionFactory), BatchStrategies.scan(1000));
        return RedisCacheManager
            .builder(writer)
            .cacheDefaults(defaultConfig)
            .withInitialCacheConfigurations(cacheConfigs)
            .transactionAware()
            .build();
    }


}

