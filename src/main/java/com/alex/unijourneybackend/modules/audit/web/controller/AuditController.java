package com.alex.unijourneybackend.modules.audit.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.time.Instant;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.web.Paging;
import com.alex.unijourneybackend.common.web.hateoas.PagedModels;
import com.alex.unijourneybackend.modules.audit.application.query.actions.GetAuditActionsQuery;
import com.alex.unijourneybackend.modules.audit.application.query.search.SearchAuditEventsQuery;
import com.alex.unijourneybackend.modules.audit.application.readmodel.AuditEntryView;
import com.alex.unijourneybackend.modules.audit.application.readmodel.AuditSearch;
import com.alex.unijourneybackend.modules.audit.web.model.AuditEventModel;

/** Audit trail search for administrators, newest first. */
@RestController
@RequestMapping(path = "/api/v1/audit-events")
@PreAuthorize("hasRole('ADMIN')")  // second line of defence besides paths-by-role-mappings.json
public class AuditController {

    private final QueryBus queryBus;

    public AuditController(QueryBus queryBus) {
        this.queryBus = queryBus;
    }

    @GetMapping
    public ResponseEntity<PagedModel<AuditEventModel>> search(
        @RequestParam(required = false) String actor,
        @RequestParam(required = false) String action,
        @RequestParam(required = false) String targetType,
        @RequestParam(required = false) String targetId,
        @RequestParam(required = false) String outcome,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
        @RequestParam(defaultValue = Paging.DEFAULT_PAGE) int page,
        @RequestParam(defaultValue = Paging.DEFAULT_SIZE) int size
    ) {
        PageQuery pageQuery = Paging.of(page, size);
        AuditSearch search = new AuditSearch(actor, action, targetType, targetId, outcome, from, to);
        PageResult<AuditEntryView> result = queryBus.dispatch(new SearchAuditEventsQuery(search, pageQuery));
        return ResponseEntity.ok(PagedModels.of(
            result.content().stream().map(view -> new AuditEventModel(view)).toList(),
            pageQuery,
            result.totalElements(),
            p -> linkTo(methodOn(AuditController.class)
                .search(actor, action, targetType, targetId, outcome, from, to, p, pageQuery.size())).withSelfRel()));
    }

    /** The actions recorded so far (for the filter of the search form). */
    @GetMapping("/actions")
    public ResponseEntity<List<String>> actions() {
        return ResponseEntity.ok(queryBus.dispatch(new GetAuditActionsQuery()));
    }
}
