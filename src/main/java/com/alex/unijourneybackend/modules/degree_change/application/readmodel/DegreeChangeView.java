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
    Evaluation evaluation,
    Set<Action> actions
) {

    public DegreeChangeView {
        attachments = List.copyOf(attachments);
        actions = Set.copyOf(actions);
    }

    /**
     * The professor's answer, null while there is none.
     *
     * @param note      the reasons of a refusal, a comment on an acceptance or null
     * @param entryYear null for a refusal
     * @param confirmBy until when the student can confirm, null unless the request waits for that
     */
    public record Evaluation(Instant at, String note, Integer entryYear, Instant confirmBy, List<Recognized> recognized) {
        public Evaluation {
            recognized = List.copyOf(recognized);
        }
    }

    /** A course of the new plan that counts as passed, and the exams it comes from. */
    public record Recognized(String course, int cfu, int grade, boolean honors, List<String> exams) {}

    public record File(UUID id, String fileName, String mediaType, int size, Instant uploadedAt) {}
}
