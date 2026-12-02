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
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.PropertyAccessor;

import com.alex.unijourneybackend.modules.degree_course.application.query.catalog.DegreeCourseCatalog;
import com.alex.unijourneybackend.modules.degree_course.application.query.catalog.GetDegreeCourseCatalogHandler;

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
     * Configura un CacheManager personalizzato per Redis.
     * - Serializza in JSON (leggibile)
     * - Imposta TTL specifici per ciascuna cache
     * - Does not cache nulls (disableCachingNullValues)
     */
    @Bean
    @SuppressWarnings("unused")
    CacheManager cacheManager(RedisConnectionFactory redisConnectionFactory) {

        // 🔹 Serializzatore chiavi (String)
        StringRedisSerializer keySerializer = new StringRedisSerializer();

        // 🔹 Serializzatore valori (JSON, Jackson 3)
        GenericJacksonJsonRedisSerializer valueSerializer = GenericJacksonJsonRedisSerializer.builder()
            .customize(builder -> builder
                .changeDefaultPropertyInclusion(incl -> incl.withValueInclusion(JsonInclude.Include.NON_NULL))
                .changeDefaultVisibility(vc -> vc.withVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY)))
            .build();

        // 🔹 Configurazione base (default)
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration
            .defaultCacheConfig()
            .entryTtl(Objects.requireNonNull(Duration.ofMinutes(10))) // TTL default = 10 minuti
            .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(keySerializer))
            .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(valueSerializer))
            .disableCachingNullValues();

        // 🔹 TTL personalizzati per cache specifiche
        Map<String, RedisCacheConfiguration> cacheConfigs = new HashMap<>();
        // Degree-course catalog: 30 minutes, typed serializer (no "@class" in the JSON, so
        // renaming/moving the class does not break entries already cached after a redeploy).
        cacheConfigs.put(GetDegreeCourseCatalogHandler.CACHE_NAME, defaultConfig
            .entryTtl(Objects.requireNonNull(Duration.ofMinutes(30)))
            .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(
                new JacksonJsonRedisSerializer<>(DegreeCourseCatalog.class))));

        // 🔹 Creazione del CacheManager
        return RedisCacheManager
            .builder(Objects.requireNonNull(redisConnectionFactory))
            .cacheDefaults(defaultConfig)
            .withInitialCacheConfigurations(cacheConfigs)
            .transactionAware()
            .build();
    }


}

