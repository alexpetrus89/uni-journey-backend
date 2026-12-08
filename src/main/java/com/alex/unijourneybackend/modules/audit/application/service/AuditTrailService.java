package com.alex.unijourneybackend.modules.audit.application.service;

import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.audit.AuditRecord;
import com.alex.unijourneybackend.common.application.audit.AuditTrail;
import com.alex.unijourneybackend.modules.audit.application.port.out.AuditEventRepositoryPort;

/** Writes audit records, each in its own transaction (independent of the use case's outcome). */
@Service
public class AuditTrailService implements AuditTrail {

    private final AuditEventRepositoryPort repository;

    public AuditTrailService(AuditEventRepositoryPort repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void append(AuditRecord entry) {
        repository.append(Objects.requireNonNull(entry, "entry must not be null"));
    }
}
