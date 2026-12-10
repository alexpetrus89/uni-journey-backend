package com.alex.unijourneybackend.infrastructure.metrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

class UniJourneyStateMetricsTest {

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();

    @Test
    void readsTheStateOncePerIntervalWhateverTheNumberOfGauges() {
        when(jdbc.queryForObject(anyString(), eq(Number.class))).thenReturn(3L);
        new UniJourneyStateMetrics(jdbc).bindTo(registry);

        double upcoming = registry.get("unijourney.appeals.upcoming").gauge().value();
        registry.get("unijourney.accounts.multi.role").gauge().value();
        registry.get("unijourney.outbox.oldest.unsent.age").gauge().value();

        assertThat(upcoming).isEqualTo(3d);
        // four single-value queries, read once for all gauges
        verify(jdbc, times(4)).queryForObject(anyString(), eq(Number.class));
        assertThat(registry.get("unijourney.accounts").tag("role", "STUDENT").gauge().value()).isZero();
        assertThat(registry.get("unijourney.notification.deliveries").tag("status", "FAILED").gauge().value()).isZero();
    }

    @Test
    void aDatabaseOutageLeavesTheGaugesEmpty() {
        when(jdbc.queryForObject(anyString(), eq(Number.class)))
            .thenThrow(new DataAccessResourceFailureException("down"));
        new UniJourneyStateMetrics(jdbc).bindTo(registry);

        assertThat(registry.get("unijourney.appeals.upcoming").gauge().value()).isNaN();
    }
}
