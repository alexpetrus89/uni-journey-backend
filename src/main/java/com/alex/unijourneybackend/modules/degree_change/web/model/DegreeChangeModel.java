package com.alex.unijourneybackend.modules.degree_change.web.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** HAL representation of a request: a link for each thing the student may do now. */
@Relation(itemRelation = "request", collectionRelation = "requests")
public class DegreeChangeModel extends RepresentationModel<DegreeChangeModel> {

    /** What the request says; its actions become links. */
    public record Content(
        UUID id, String status, String register, String from, UUID destinationId, String destination, String curriculum,
        String motivation, String notes, Instant createdAt, Instant submittedAt, Instant closedAt,
        DegreeChangeView.Evaluation evaluation
    ) {
        public static Content of(DegreeChangeView view) {
            return new Content(view.id(), view.status().name(), view.register(), view.from(), view.destinationId(), view.destination(),
                view.curriculum(), view.motivation(), view.notes(), view.createdAt(), view.submittedAt(), view.closedAt(),
                view.evaluation());
        }
    }

    private final Content content;
    private final List<AttachmentModel> attachments;

    public DegreeChangeModel(DegreeChangeView view, List<AttachmentModel> attachments) {
        this.content = Content.of(view);
        this.attachments = List.copyOf(attachments);
    }

    @JsonUnwrapped
    public Content getContent() { return content; }

    public List<AttachmentModel> getAttachments() { return attachments; }

    /** A file of the request: {@code self} downloads it. */
    public static class AttachmentModel extends RepresentationModel<AttachmentModel> {

        private final DegreeChangeView.File file;

        public AttachmentModel(DegreeChangeView.File file) {
            this.file = file;
        }

        @JsonUnwrapped
        public DegreeChangeView.File getFile() { return file; }
    }
}
