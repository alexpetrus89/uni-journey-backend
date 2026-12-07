package com.alex.unijourneybackend.modules.audit.web.model;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.audit.application.readmodel.AuditEntryView;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** HAL representation of an audit record: read-only, so it carries no action links. */
@Relation(itemRelation = "auditEvent", collectionRelation = "auditEvents")
public class AuditEventModel extends RepresentationModel<AuditEventModel> {

    private final AuditEntryView view;

    public AuditEventModel(AuditEntryView view) {
        this.view = view;
    }

    @JsonUnwrapped
    public AuditEntryView getEvent() {
        return view;
    }
}
