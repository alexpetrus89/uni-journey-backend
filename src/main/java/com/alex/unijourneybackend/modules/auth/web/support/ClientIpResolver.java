package com.alex.unijourneybackend.modules.auth.web.support;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Resolves the real client IP.
 * <p>
 * X-Forwarded-For is only honoured when the request actually comes from a
 * trusted proxy, and the chain is walked from the RIGHT, skipping trusted
 * hops. Reading the leftmost entry (as a naive implementation does) lets any
 * client forge its own IP and bypass rate limiting.
 */
@Component
public class ClientIpResolver {

    private static final Logger log = LoggerFactory.getLogger(ClientIpResolver.class);
    private static final String XFF_HEADER = "X-Forwarded-For";
    private static final String FALLBACK_IP = "0.0.0.0";

    private final boolean enabled;
    private final List<CidrRange> trusted;

    public ClientIpResolver(TrustedProxyProperties properties) {
        this.enabled = properties.enabled();
        this.trusted = properties.trustedCidrs().stream().map(CidrRange::parse).toList();
    }

    public String resolve(HttpServletRequest request) {
        String remoteAddr = normalize(request.getRemoteAddr());

        // Proxy support disabled, or request did not come from a trusted hop:
        // the only trustworthy value is the TCP peer address.
        if (!enabled || !isTrusted(remoteAddr)) return remoteAddr;

        String header = request.getHeader(XFF_HEADER);

        if (!StringUtils.hasText(header)) return remoteAddr;

        List<String> chain = new ArrayList<>(List.of(header.split(",")));
        // Walk right-to-left: the last untrusted entry is the real client.
        for (int i = chain.size() - 1; i >= 0; i--) {
            String candidate = normalize(chain.get(i).trim());
            if (!isIpLiteral(candidate)) return remoteAddr;
            if (candidate.isEmpty()) continue;
            if (!isTrusted(candidate)) return candidate;
        }

        // Whole chain is trusted infrastructure: fall back to the closest hop.
        return remoteAddr;
    }

    private boolean isTrusted(String ip) {
        return trusted.stream().anyMatch(range -> range.contains(ip));
    }

    private String normalize(String ip) {
        if (!StringUtils.hasText(ip)) return FALLBACK_IP;
        // strip IPv6 brackets and any :port suffix on IPv4
        String value = ip.trim();
        if (value.startsWith("[")) {
            int end = value.indexOf(']');
            return end > 0 ? value.substring(1, end) : value;
        }
        int colon = value.indexOf(':');
        if (colon > 0 && value.indexOf(':', colon + 1) < 0)
            return value.substring(0, colon);
        return value;
    }


    /** Minimal CIDR matcher, IPv4 and IPv6. */
    record CidrRange(byte[] network, int prefixLength) {

        @Override
        public boolean equals(Object object) {
            if (this == object) return true;
            if (!(object instanceof CidrRange(byte[] otherNetwork, int otherPrefixLength))) return false;

            return prefixLength == otherPrefixLength
                && Arrays.equals(network, otherNetwork);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(network) + prefixLength;
        }

        @Override
        public String toString() {
            return "CidrRange[network=" + Arrays.toString(network)
                + ", prefixLength=" + prefixLength + "]";
        }

        static CidrRange parse(String cidr) {
            try {
                String[] parts = cidr.split("/");
                InetAddress address = InetAddress.getByName(parts[0]);
                int prefix = parts.length > 1
                    ? Integer.parseInt(parts[1])
                    : address.getAddress().length * 8;
                return new CidrRange(address.getAddress(), prefix);
            } catch (UnknownHostException | NumberFormatException e) {
                throw new IllegalArgumentException("Invalid CIDR: " + cidr, e);
            }
        }

        boolean contains(String ip) {
            if (!isIpLiteral(ip)) return false;
            try {
                byte[] target = InetAddress.getByName(ip).getAddress();
                if (target.length != network.length) return false;

                int fullBytes = prefixLength / 8;
                int remainingBits = prefixLength % 8;

                for (int i = 0; i < fullBytes; i++)
                    if (target[i] != network[i]) return false;

                if (remainingBits == 0) return true;

                int mask = (0xFF00 >> remainingBits) & 0xFF;
                return (target[fullBytes] & mask) == (network[fullBytes] & mask);
            } catch (UnknownHostException _) {
                log.debug("Unparsable IP in forwarded chain: {}", ip);
                return false;
            }
        }
    }


    private static boolean isIpLiteral(String value) {
        return value.matches(value.contains(":")
            ? "[0-9a-fA-F:.]+" // IPv6 (un hostname non può contenere ':')
            : "\\d{1,3}(\\.\\d{1,3}){3}"); // IPv4
    }



}
