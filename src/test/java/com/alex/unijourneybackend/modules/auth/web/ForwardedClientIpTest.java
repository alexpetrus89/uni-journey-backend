package com.alex.unijourneybackend.modules.auth.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicReference;

import org.apache.catalina.filters.RemoteIpFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterConfig;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.ServletException;

/**
 * The client IP the per-IP login limit sees. application.properties uses
 * {@code server.request.header.forwarded.strategy=web-server}: Tomcat's RemoteIpValve, configured with our
 * {@code internal-proxies}. RemoteIpFilter is the same logic as a servlet filter, so this test runs
 * it with the very regex from application.properties.
 */
class ForwardedClientIpTest {

    private RemoteIpFilter filter;

    @BeforeEach
    void setUp() throws IOException, ServletException {
        Properties properties = new Properties();
        try (InputStream in = getClass().getResourceAsStream("/application.properties")) {
            properties.load(in);
        }
        assertThat(properties.getProperty("server.request.header.forwarded.strategy")).isEqualTo("web-server");

        MockFilterConfig config = new MockFilterConfig();
        config.addInitParameter("internalProxies", properties.getProperty("server.tomcat.remoteip.internal-proxies"));
        config.addInitParameter("remoteIpHeader", "X-Forwarded-For");
        config.addInitParameter("protocolHeader", "X-Forwarded-Proto");
        filter = new RemoteIpFilter();
        filter.init(config);
    }

    private String clientIp(String peer, String forwardedFor) throws IOException, ServletException {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        request.setRemoteAddr(peer);
        if (forwardedFor != null) request.addHeader("X-Forwarded-For", forwardedFor);
        AtomicReference<String> seen = new AtomicReference<>();
        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set(req.getRemoteAddr()));
        return seen.get();
    }

    @Test
    void aClientTalkingToTheBackendDirectlyCannotChooseItsIp() throws Exception {
        assertThat(clientIp("203.0.113.7", "10.9.9.9")).isEqualTo("203.0.113.7");
    }

    @Test
    void behindNginxTheRealClientIsTheRightmostEntryNotTheForgedOne() throws Exception {
        // the client sends "X-Forwarded-For: 10.9.9.9"; nginx appends the address it saw
        assertThat(clientIp("172.18.0.4", "10.9.9.9, 203.0.113.7")).isEqualTo("203.0.113.7");
        assertThat(clientIp("172.18.0.4", "203.0.113.7")).isEqualTo("203.0.113.7");
    }

    @Test
    void theAngularDevServerOnLocalhostIsAProxyToo() throws Exception {
        assertThat(clientIp("127.0.0.1", "203.0.113.7")).isEqualTo("203.0.113.7");
        assertThat(clientIp("127.0.0.1", null)).isEqualTo("127.0.0.1");
    }

    @Test
    void aMachineOnTheLanIsNotTrustedAsAProxy() throws Exception {
        assertThat(clientIp("192.168.1.50", "10.9.9.9")).isEqualTo("192.168.1.50");
    }
}
