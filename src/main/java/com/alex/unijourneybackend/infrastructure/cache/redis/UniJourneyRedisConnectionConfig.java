package com.alex.unijourneybackend.infrastructure.cache.redis;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.data.redis.autoconfigure.ClientResourcesBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Lettuce client settings that Spring Boot's properties do not cover. */
@Configuration
public class UniJourneyRedisConnectionConfig {

    /** See {@link RedisAddressMapping}: only when {@code app.redis.address-mapping} is set. */
    @Bean
    ClientResourcesBuilderCustomizer redisAddressMapping(@Value("${app.redis.address-mapping:}") String spec) {
        RedisAddressMapping mapping = RedisAddressMapping.parse(spec);
        return builder -> {
            if (!mapping.isEmpty())
                builder.socketAddressResolver(mapping.resolver());
        };
    }
}
