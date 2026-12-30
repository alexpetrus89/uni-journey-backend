package com.alex.unijourneybackend.modules.degree_change.web.model;

import java.util.List;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.degree_change.application.readmodel.RequestToEvaluate;
import com.alex.unijourneybackend.modules.degree_change.web.model.DegreeChangeModel.AttachmentModel;
import com.alex.unijourneybackend.modules.degree_change.web.model.DegreeChangeModel.Content;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** A request as the professor sees it: {@code self} opens it. */
@Relation(itemRelation = "request", collectionRelation = "requests")
public class RequestToEvaluateModel extends RepresentationModel<RequestToEvaluateModel> {

    private final RequestToEvaluate row;
    private final List<AttachmentModel> attachments;

    public RequestToEvaluateModel(RequestToEvaluate row, List<AttachmentModel> attachments) {
        this.row = row;
        this.attachments = List.copyOf(attachments);
    }

    @JsonUnwrapped
    public Content getContent() { return Content.of(row.request()); }
    public String getFirstName() { return row.firstName(); }
    public String getLastName() { return row.lastName(); }
    public List<AttachmentModel> getAttachments() { return attachments; }
}
