package com.alex.unijourneybackend.infrastructure.audit;

import java.util.Objects;

import com.alex.unijourneybackend.common.application.audit.AuditRecord;
import com.alex.unijourneybackend.common.application.audit.AuditTrail;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

/**
 * {@link AuditTrail} decorator that counts the records it could not write. Whoever writes a record goes
 * on without it, so that a broken audit trail does not stop the university; somebody must be told,
 * though, because an action without a trace cannot be answered for later. Grafana alerts on
 * {@code unijourney_audit_write_failures_total} (docs/runbooks/alerts.md#audit-write-failures).
 */
public final class MeteredAuditTrail implements AuditTrail {

    static final String COUNTER = "unijourney.audit.write.failures";

    private final AuditTrail delegate;
    private final Counter failures;

    public MeteredAuditTrail(AuditTrail delegate, MeterRegistry registry) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
        // registered at 0: increase() does not see a series that is born with the value 1
        this.failures = Counter.builder(COUNTER)
            .description("Audit records that could not be written")
            .register(registry);
    }

    @Override
    public void append(AuditRecord entry) {
        try {
            delegate.append(entry);
        } catch (RuntimeException ex) {
            failures.increment();
            throw ex;
        }
    }
}
