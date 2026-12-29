package com.alex.unijourneybackend.infrastructure.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.application.audit.AuditRecord;
import com.alex.unijourneybackend.common.application.audit.AuditTrail;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

class MeteredAuditTrailTest {

    @Test
    void aRecordThatCannotBeWrittenIsCountedAndReported() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        AuditTrail table = mock(AuditTrail.class);
        AuditTrail trail = new MeteredAuditTrail(table, registry);
        IllegalStateException failure = new IllegalStateException("database down");
        AuditRecord entry = mock(AuditRecord.class);
        assertThat(registry.get(MeteredAuditTrail.COUNTER).counter().count()).isZero();

        doNothing().doThrow(failure).when(table).append(any());
        trail.append(entry);
        assertThat(registry.get(MeteredAuditTrail.COUNTER).counter().count()).isZero();

        assertThatThrownBy(() -> trail.append(entry)).isSameAs(failure);
        assertThat(registry.get(MeteredAuditTrail.COUNTER).counter().count()).isEqualTo(1);
    }
}
