package com.alex.unijourneybackend.modules.audit.application.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.audit.application.api.AuditHistory;
import com.alex.unijourneybackend.modules.audit.application.port.out.AuditEventRepositoryPort;
import com.alex.unijourneybackend.modules.audit.application.readmodel.AuditEntryView;

@Service
public class AuditHistoryService implements AuditHistory {

    private final AuditEventRepositoryPort repository;

    public AuditHistoryService(AuditEventRepositoryPort repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuditEntryView> concerning(String username, String accountId, int limit) {
        return repository.concerning(username, accountId, limit);
    }
}
