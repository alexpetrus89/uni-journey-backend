package com.alex.unijourneybackend.infrastructure.cache.redis;

import java.util.LinkedHashMap;
import java.util.Map;

import io.lettuce.core.internal.HostAndPort;
import io.lettuce.core.resource.MappingSocketAddressResolver;
import io.lettuce.core.resource.SocketAddressResolver;

/**
 * Rewrites the Redis addresses Lettuce connects to, e.g. {@code redis-1:6379=127.0.0.1:6379}.
 *
 * <p>Sentinel answers "the primary is redis-2:6379": a name that exists only inside the Docker
 * network. A backend running on the host reaches the same node through the port published for it,
 * so every address coming from Sentinel goes through this table first. Addresses not in the table
 * (the sentinels themselves, a backend in a container) are used as they are.
 *
 * @param mappings from address to address, both {@code host:port}
 */
public record RedisAddressMapping(Map<HostAndPort, HostAndPort> mappings) {

    public RedisAddressMapping {
        mappings = Map.copyOf(mappings);
    }

    /** {@code "redis-1:6379=127.0.0.1:6379,redis-2:6379=127.0.0.1:6380"}; blank = no mapping. */
    public static RedisAddressMapping parse(String spec) {
        Map<HostAndPort, HostAndPort> mappings = new LinkedHashMap<>();
        if (spec != null && !spec.isBlank()) {
            for (String entry : spec.split(",")) {
                String[] fromTo = entry.trim().split("=");
                if (fromTo.length != 2)
                    throw new IllegalArgumentException(
                        "app.redis.address-mapping: expected host:port=host:port, got '" + entry.trim() + "'");
                mappings.put(HostAndPort.parse(fromTo[0].trim()), HostAndPort.parse(fromTo[1].trim()));
            }
        }
        return new RedisAddressMapping(mappings);
    }

    public boolean isEmpty() {
        return mappings.isEmpty();
    }

    public HostAndPort apply(HostAndPort address) {
        return mappings.getOrDefault(address, address);
    }

    /** Lettuce resolver applying the table before every connection (sentinels, primary, reconnects). */
    public SocketAddressResolver resolver() {
        return MappingSocketAddressResolver.create(this::apply);
    }
}
