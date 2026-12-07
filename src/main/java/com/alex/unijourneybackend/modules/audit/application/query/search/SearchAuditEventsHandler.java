package com.alex.unijourneybackend.modules.audit.application.query.search;

import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.audit.application.port.out.AuditEventRepositoryPort;
import com.alex.unijourneybackend.modules.audit.application.readmodel.AuditEntryView;
import com.alex.unijourneybackend.modules.audit.application.readmodel.AuditSearch;

@Service
public class SearchAuditEventsHandler implements QueryHandler<SearchAuditEventsQuery, PageResult<AuditEntryView>> {

    private final AuditEventRepositoryPort repository;

    public SearchAuditEventsHandler(AuditEventRepositoryPort repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<AuditEntryView> handle(SearchAuditEventsQuery query) {
        AuditSearch search = query.search() == null ? AuditSearch.none() : query.search();
        return repository.search(search, Objects.requireNonNull(query.pageQuery(), "pageQuery must not be null"));
    }
}
