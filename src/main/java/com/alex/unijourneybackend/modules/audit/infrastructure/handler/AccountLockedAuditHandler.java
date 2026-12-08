package com.alex.unijourneybackend.modules.audit.infrastructure.handler;

import java.util.Map;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.application.audit.AuditOutcome;
import com.alex.unijourneybackend.common.application.audit.AuditRecord;
import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.AuditTrail;
import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.common.events.application.port.in.DomainEventHandler;
import com.alex.unijourneybackend.modules.user.domain.event.AccountLockedEvent;

import tools.jackson.databind.ObjectMapper;

/**
 * An account locked by too many wrong passwords is a security event nobody acted on directly:
 * it reaches the audit trail from its domain event (idempotent through the inbox), as done by the
 * system.
 */
@Component
public class AccountLockedAuditHandler implements DomainEventHandler {

    private final ObjectMapper mapper;
    private final AuditTrail trail;

    public AccountLockedAuditHandler(ObjectMapper mapper, AuditTrail trail) {
        this.mapper = mapper;
        this.trail = trail;
    }

    @Override
    public String consumerName() {
        return "audit.account-locked";
    }

    @Override
    public String eventType() {
        return AccountLockedEvent.EVENT_TYPE;
    }

    @Override
    public void handle(DomainEventEnvelope envelope) {
        AccountLockedEvent event = mapper.readValue(envelope.payload(), AccountLockedEvent.class);
        trail.append(new AuditRecord(
            event.occurredAt(),
            null,
            null,
            "ACCOUNT_LOCKED",
            AuditTarget.of("ACCOUNT", event.userId()),
            AuditOutcome.SUCCESS,
            null,
            null,
            Map.of("username", event.username(), "reason", "too many failed sign-ins")));
    }
}
