package com.alex.unijourneybackend.modules.audit.application.port.out;

import java.time.Instant;
import java.util.List;

import com.alex.unijourneybackend.common.application.audit.AuditRecord;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.audit.application.readmodel.AuditEntryView;
import com.alex.unijourneybackend.modules.audit.application.readmodel.AuditSearch;

public interface AuditEventRepositoryPort {

    void append(AuditRecord entry);

    /** Newest first. */
    PageResult<AuditEntryView> search(AuditSearch search, PageQuery page);

    /** Records whose actor is {@code username} or whose target id is the username or the account id. */
    List<AuditEntryView> concerning(String username, String accountId, int limit);

    /** The distinct actions recorded so far, for the search form. */
    List<String> actions();

    /** Deletes the records older than {@code cutoff}, never one younger than a year; returns how many. */
    int deleteOlderThan(Instant cutoff);
}
