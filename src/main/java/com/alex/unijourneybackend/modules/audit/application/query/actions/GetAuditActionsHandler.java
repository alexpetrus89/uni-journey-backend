package com.alex.unijourneybackend.modules.audit.application.query.actions;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.audit.application.port.out.AuditEventRepositoryPort;

@Service
public class GetAuditActionsHandler implements QueryHandler<GetAuditActionsQuery, List<String>> {

    private final AuditEventRepositoryPort repository;

    public GetAuditActionsHandler(AuditEventRepositoryPort repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> handle(GetAuditActionsQuery query) {
        return repository.actions();
    }
}
