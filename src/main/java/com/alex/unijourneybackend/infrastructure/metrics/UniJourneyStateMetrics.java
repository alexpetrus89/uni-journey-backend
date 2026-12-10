package com.alex.unijourneybackend.infrastructure.metrics;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;

/**
 * Gauges with the current state of the university and of the event pipeline, read with a few
 * {@code count(*)} queries. Prometheus scrapes every 15 s; the queries run at most once per
 * {@link #MAX_AGE} whatever the number of gauges and scrapes.
 *
 * <ul>
 *   <li>{@code unijourney.accounts{role}}: active accounts holding each role;</li>
 *   <li>{@code unijourney.accounts.multi.role}: active accounts with more than one role;</li>
 *   <li>{@code unijourney.appeals.upcoming} and {@code unijourney.appeals.bookings.upcoming};</li>
 *   <li>{@code unijourney.outbox.messages{status}} and {@code unijourney.outbox.oldest.unsent.age}
 *       (seconds): a growing backlog means Kafka or the relay is stuck and notifications are late;</li>
 *   <li>{@code unijourney.notification.deliveries{status}}: e-mail and WebSocket deliveries; a
 *       FAILED one gave up after every attempt and the recipient never got it.</li>
 * </ul>
 * A failing query leaves the gauge empty (NaN) instead of breaking the scrape.
 */
@Component
public class UniJourneyStateMetrics implements MeterBinder {

    private static final Logger log = LoggerFactory.getLogger(UniJourneyStateMetrics.class);
    static final Duration MAX_AGE = Duration.ofSeconds(30);

    static final List<String> ROLES = List.of("ADMIN", "PROFESSOR", "STUDENT");
    static final List<String> OUTBOX_STATUSES = List.of("PENDING", "PROCESSING", "SENT", "FAILED");
    static final List<String> DELIVERY_STATUSES = List.of("PENDING", "PROCESSING", "ACCEPTED", "SKIPPED", "FAILED");

    private static final String ACCOUNTS_BY_ROLE = """
        select r.role, count(*) from auth.user_roles r
        join auth.users u on u.id = r.user_id
        where u.deleted = false
        group by r.role""";
    
    private static final String MULTI_ROLE_ACCOUNTS = """
        select count(*) from (
            select r.user_id from auth.user_roles r
            join auth.users u on u.id = r.user_id
            where u.deleted = false
            group by r.user_id having count(*) > 1) multi""";
    
    private static final String UPCOMING_APPEALS = "select count(*) from academic.examination_appeals where date >= current_date";
    
    private static final String UPCOMING_BOOKINGS = """
        select count(*) from academic.examination_appeal_registers r
        join academic.examination_appeals a on a.examination_appeal_id = r.examination_appeal_id
        where a.date >= current_date""";
    
    private static final String OUTBOX_BY_STATUS = "select status, count(*) from events.outbox_message group by status";

    private static final String OLDEST_UNSENT_AGE = """
        select coalesce(extract(epoch from (now() - min(created_at))), 0) from events.outbox_message
        where status in ('PENDING', 'PROCESSING')""";

    private static final String DELIVERIES_BY_STATUS = "select status, count(*) from communication.notification_delivery group by status";

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private Map<String, Double> snapshot = Map.of();
    private Instant takenAt = Instant.EPOCH;

    @Autowired   // two constructors: Spring must be told which one to use
    public UniJourneyStateMetrics(JdbcTemplate jdbc) {
        this(jdbc, Clock.systemUTC());
    }

    UniJourneyStateMetrics(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        for (String role : ROLES)
            gauge(registry, "unijourney.accounts", "Active accounts holding the role", "role:" + role, "role", role);
        gauge(registry, "unijourney.accounts.multi.role", "Active accounts with more than one role", "multiRole");
        gauge(registry, "unijourney.appeals.upcoming", "Exam appeals from today on", "appeals");
        gauge(registry, "unijourney.appeals.bookings.upcoming", "Bookings on exam appeals from today on", "bookings");
        for (String status : OUTBOX_STATUSES)
            gauge(registry, "unijourney.outbox.messages", "Domain events in the outbox", "outbox:" + status, "status", status);
        for (String status : DELIVERY_STATUSES)
            gauge(registry, "unijourney.notification.deliveries", "Notification deliveries (e-mail, WebSocket)", "delivery:" + status, "status", status);
        Gauge.builder("unijourney.outbox.oldest.unsent.age", this, m -> m.value("oldestUnsent"))
            .description("Age of the oldest domain event not yet sent to Kafka")
            .baseUnit("seconds")
            .register(registry);
    }

    private void gauge(MeterRegistry registry, String name, String description, String key, String... tags) {
        Gauge.builder(name, this, m -> m.value(key)).description(description).tags(tags).register(registry);
    }

    double value(String key) {
        return snapshot().getOrDefault(key, Double.NaN);
    }

    private synchronized Map<String, Double> snapshot() {
        Instant now = clock.instant();
        if (Duration.between(takenAt, now).compareTo(MAX_AGE) >= 0) {
            snapshot = read();
            takenAt = now;
        }
        return snapshot;
    }

    private Map<String, Double> read() {
        Map<String, Double> values = new HashMap<>();
        try {
            ROLES.forEach(role -> values.put("role:" + role, 0d));
            jdbc.query(ACCOUNTS_BY_ROLE, rs -> { values.put("role:" + rs.getString(1), rs.getDouble(2)); });
            values.put("multiRole", single(MULTI_ROLE_ACCOUNTS));
            values.put("appeals", single(UPCOMING_APPEALS));
            values.put("bookings", single(UPCOMING_BOOKINGS));
            OUTBOX_STATUSES.forEach(status -> values.put("outbox:" + status, 0d));
            jdbc.query(OUTBOX_BY_STATUS, rs -> { values.put("outbox:" + rs.getString(1), rs.getDouble(2)); });
            values.put("oldestUnsent", single(OLDEST_UNSENT_AGE));
            DELIVERY_STATUSES.forEach(status -> values.put("delivery:" + status, 0d));
            jdbc.query(DELIVERIES_BY_STATUS, rs -> { values.put("delivery:" + rs.getString(1), rs.getDouble(2)); });
        } catch (RuntimeException ex) {
            log.debug("State metrics not available: {}", ex.getMessage());
        }
        return Map.copyOf(values);
    }

    private double single(String sql) {
        Number n = jdbc.queryForObject(sql, Number.class);
        return n == null ? 0d : n.doubleValue();
    }


}
