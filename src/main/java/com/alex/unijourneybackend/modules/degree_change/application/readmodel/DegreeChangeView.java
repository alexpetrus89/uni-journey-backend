package com.alex.unijourneybackend.modules.degree_change.application.readmodel;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.alex.unijourneybackend.modules.degree_change.domain.enums.DegreeChangeStatus;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest.Action;

/** A request as its student sees it, with what may be done on it now. */
public record DegreeChangeView(
    UUID id,
    DegreeChangeStatus status,
    String register,
    String from,
    UUID destinationId,
    String destination,
    String curriculum,
    String motivation,
    String notes,
    Instant createdAt,
    Instant submittedAt,
    Instant closedAt,
    List<File> attachments,
    Set<Action> actions
) {

    public DegreeChangeView {
        attachments = List.copyOf(attachments);
        actions = Set.copyOf(actions);
    }

    public record File(UUID id, String fileName, String mediaType, int size, Instant uploadedAt) {}
}
