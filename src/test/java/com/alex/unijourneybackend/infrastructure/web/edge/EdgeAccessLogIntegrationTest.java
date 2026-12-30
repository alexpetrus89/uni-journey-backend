package com.alex.unijourneybackend.infrastructure.web.edge;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.SSLContext;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.output.WaitingConsumer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.MountableFile;

import com.alex.unijourneybackend.testsupport.tls.TestPki;

/**
 * What the real configuration of docker/nginx writes in the access log, which Alloy copies to Loki:
 * the path of every request, never its query string nor the one of the page it came from. Both may
 * hold a one-time code. Requires Docker.
 */
class EdgeAccessLogIntegrationTest {

    private static final TestPki PKI = new TestPki();
    private static GenericContainer<?> nginx;

    @BeforeAll
    static void start() {
        TestPki.Issued edge = PKI.issue("localhost", List.of("DNS:localhost"));
        nginx = new GenericContainer<>("nginx:1.31-alpine");
        nginx.addExposedPort(443);
        nginx.addExposedPort(80);
        // both upstreams are nginx's own plain HTTP server, which answers every path with a redirect
        nginx.addEnv("BACKEND_UPSTREAM", "127.0.0.1:80");
        nginx.addEnv("BACKEND_UPSTREAM_OPTIONS", "");
        nginx.addEnv("FRONTEND_UPSTREAM", "127.0.0.1:80");
        nginx.addEnv("NGINX_HSTS", "max-age=300");
        for (String file : List.of("nginx.conf", "security-headers.conf", "proxy-headers.conf", "tls.conf", "templates"))
            nginx.withCopyToContainer(MountableFile.forHostPath("docker/nginx/" + file), "/etc/nginx/" + file);
        nginx.withCopyToContainer(Transferable.of(edge.certificatePem()), "/etc/nginx/tls/edge.crt");
        nginx.withCopyToContainer(Transferable.of(edge.privateKeyPem()), "/etc/nginx/tls/edge.key");
        nginx.withCopyToContainer(Transferable.of(PKI.caCertificatePem()), "/etc/nginx/tls/ca.crt");
        nginx.setWaitStrategy(Wait.forListeningPort());
        nginx.start();
    }

    @AfterAll
    static void stop() {
        if (nginx != null) nginx.stop();
    }

    @Test
    void theAccessLogHasThePathButNoQueryString() throws Exception {
        SSLContext tls = SSLContext.getInstance("TLS");
        tls.init(null, PKI.trustManagerFactory().getTrustManagers(), null);
        String origin = "https://localhost:" + nginx.getMappedPort(443);

        try (HttpClient browser = HttpClient.newBuilder().sslContext(tls).build()) {
            for (String target : List.of("/reset-password?token=secret-1", "/activate-account?a=b?token=secret-2", "/last-page"))
                browser.send(HttpRequest.newBuilder(URI.create(origin + target))
                    .header("Referer", origin + "/from-page?invitation=secret-3").build(), HttpResponse.BodyHandlers.discarding());
        }

        WaitingConsumer log = new WaitingConsumer();
        nginx.followOutput(log);
        log.waitUntil(line -> line.getUtf8String().contains("/last-page"), 10, TimeUnit.SECONDS);
        assertThat(nginx.getLogs())
            .contains("\"GET /reset-password HTTP/2.0\" 301 ", "\"GET /activate-account HTTP/2.0\" 301 ",
                "\"" + origin + "/from-page\"")
            .doesNotContain("secret-");
    }

    /** Only the address of the attachments takes a body over 1 MB, and not over 6. */
    @Test
    void onlyAttachmentsMayBeLarge() throws Exception {
        SSLContext tls = SSLContext.getInstance("TLS");
        tls.init(null, PKI.trustManagerFactory().getTrustManagers(), null);
        String api = "https://localhost:" + nginx.getMappedPort(443) + "/api/v1/student/degree-changes";
        try (HttpClient browser = HttpClient.newBuilder().sslContext(tls).version(HttpClient.Version.HTTP_1_1).build()) {
            // 502: nginx took the body and looked for a backend, which this test does not have
            assertThat(statusOfUpload(browser, api + "/1/attachments", 5)).isEqualTo(502);
            assertThat(statusOfUpload(browser, api + "/1/attachments", 7)).isEqualTo(413);
            assertThat(statusOfUpload(browser, api, 2)).isEqualTo(413);
            assertThat(statusOfUpload(browser, api + "/1/attachments/2", 2)).isEqualTo(413);
        }
    }

    private static int statusOfUpload(HttpClient client, String url, int megabytes) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(url)).expectContinue(true)
            .POST(HttpRequest.BodyPublishers.ofByteArray(new byte[megabytes * 1024 * 1024])).build(),
            HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    /** A person is sent to HTTPS, a program that spoke in the clear is told (ASVS 4.1.2). */
    @Test
    void overHttpPagesAreRedirectedAndTheApiIsRefused() throws Exception {
        String origin = "http://localhost:" + nginx.getMappedPort(80);
        try (HttpClient client = HttpClient.newHttpClient()) {
            assertThat(statusOf(client, origin + "/login")).isEqualTo(301);
            assertThat(statusOf(client, origin + "/api/v1/auth/login")).isEqualTo(403);
        }
    }

    private static int statusOf(HttpClient client, String url) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
