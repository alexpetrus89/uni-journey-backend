package com.alex.unijourneybackend.modules.audit.application.query.search;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.audit.application.readmodel.AuditEntryView;
import com.alex.unijourneybackend.modules.audit.application.readmodel.AuditSearch;

public record SearchAuditEventsQuery(AuditSearch search, PageQuery pageQuery) implements Query<PageResult<AuditEntryView>> {}
