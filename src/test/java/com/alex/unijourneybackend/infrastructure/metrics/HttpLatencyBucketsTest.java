package com.alex.unijourneybackend.infrastructure.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.micrometer.metrics.autoconfigure.MetricsAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.support.ResourcePropertySource;

import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;

/**
 * The latency objectives count the requests in the bucket that ends exactly at the threshold: if
 * application.properties loses one, the objective silently has no data.
 */
class HttpLatencyBucketsTest {

    @Test
    void publishesABucketAtEachLatencyObjective() {
        new ApplicationContextRunner()
            .withInitializer(HttpLatencyBucketsTest::useApplicationProperties)
            .withConfiguration(AutoConfigurations.of(MetricsAutoConfiguration.class))
            .withBean(PrometheusMeterRegistry.class, () -> new PrometheusMeterRegistry(PrometheusConfig.DEFAULT))
            .run(context -> {
                PrometheusMeterRegistry registry = context.getBean(PrometheusMeterRegistry.class);
                registry.timer("http.server.requests").record(Duration.ofMillis(250));

                assertThat(registry.scrape().lines().filter(line -> line.startsWith("http_server_requests_seconds_bucket")))
                    .containsExactly(
                        "http_server_requests_seconds_bucket{le=\"0.1\"} 0",
                        "http_server_requests_seconds_bucket{le=\"0.3\"} 1",
                        "http_server_requests_seconds_bucket{le=\"1.0\"} 1",
                        "http_server_requests_seconds_bucket{le=\"3.0\"} 1",
                        "http_server_requests_seconds_bucket{le=\"+Inf\"} 1");
            });
    }

    /** The file alone: loading it as Spring Boot does would also follow its import of Vault. */
    private static void useApplicationProperties(ConfigurableApplicationContext context) {
        try {
            context.getEnvironment().getPropertySources()
                .addLast(new ResourcePropertySource("classpath:application.properties"));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }


}
