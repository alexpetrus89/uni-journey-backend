package com.alex.unijourneybackend.infrastructure.cache.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import io.lettuce.core.internal.HostAndPort;

class RedisAddressMappingTest {

    @Test
    void mapsTheDockerNamesToThePublishedPorts() {
        RedisAddressMapping mapping = RedisAddressMapping.parse(
            "redis-1:6379=127.0.0.1:6379, redis-2:6379=127.0.0.1:6380");

        assertThat(mapping.apply(HostAndPort.of("redis-2", 6379))).isEqualTo(HostAndPort.of("127.0.0.1", 6380));
    }

    @Test
    void leavesOtherAddressesAlone() {
        RedisAddressMapping mapping = RedisAddressMapping.parse("redis-1:6379=127.0.0.1:6379");

        assertThat(mapping.apply(HostAndPort.of("127.0.0.1", 26379))).isEqualTo(HostAndPort.of("127.0.0.1", 26379));
    }

    @Test
    void blankMeansNoMapping() {
        assertThat(RedisAddressMapping.parse("").isEmpty()).isTrue();
        assertThat(RedisAddressMapping.parse(null).isEmpty()).isTrue();
    }

    @Test
    void aMalformedEntryIsReported() {
        assertThatThrownBy(() -> RedisAddressMapping.parse("redis-1:6379"))
            .hasMessageContaining("expected host:port=host:port");
    }
}
