package com.alex.unijourneybackend.modules.degree_change.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.alex.unijourneybackend.common.domain.exception.ConflictOfInterestException;
import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.degree_change.domain.enums.DegreeChangeStatus;
import com.alex.unijourneybackend.modules.degree_change.domain.exception.AttachmentRejectedException;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * A student asks to leave a career for another degree course of the same level. The student writes a draft, with its
 * attachments, and submits it; from then on it no longer changes: a professor of the destination
 * accepts or rejects it, and until the student has moved it can be withdrawn.
 */
public class DegreeChangeRequest {

    public static final int TEXT_MAX_LENGTH = 2000;
    public static final int MAX_ATTACHMENTS = 5;
    /** How long an accepted request waits for the student: the grades and the study plan it was evaluated on do not wait for ever. */
    public static final Duration CONFIRMATION_TIME = Duration.ofDays(30);

    /** What the student fills in. */
    public record Form(DegreeCourseId destination, String curriculum, String motivation, String notes) {

        public Form {
            Guard.notNull(destination, "destination must not be null");
            curriculum = trimmed(curriculum);
            motivation = trimmed(motivation);
            notes = trimmed(notes);
            checkLength(motivation, "motivation");
            checkLength(notes, "notes");
        }

        private static String trimmed(String text) {
            return text == null || text.isBlank() ? null : text.trim();
        }

        private static void checkLength(String text, String field) {
            Guard.isTrue(text == null || text.length() <= TEXT_MAX_LENGTH, field + " must be at most " + TEXT_MAX_LENGTH + " characters");
        }
    }

    public enum Action { EDIT, DELETE, SUBMIT, ATTACH, CONFIRM, WITHDRAW }

    private final UUID id;
    private final UserId account;
    private final Register register;
    private final DegreeCourseId origin;
    private Form form;
    private DegreeChangeStatus status;
    private final Instant createdAt;
    private Instant updatedAt;
    private Instant submittedAt;
    private Instant closedAt;
    private Evaluation evaluation;
    private final List<Attachment> attachments;

    private DegreeChangeRequest(
        UUID id, UserId account, Register register, DegreeCourseId origin, Form form, DegreeChangeStatus status,
        Instant createdAt, Instant updatedAt, Instant submittedAt, Instant closedAt, Evaluation evaluation,
        List<Attachment> attachments
    ) {
        this.id = Objects.requireNonNull(id);
        this.account = Objects.requireNonNull(account);
        this.register = Objects.requireNonNull(register);
        this.origin = Objects.requireNonNull(origin);
        this.form = Objects.requireNonNull(form);
        this.status = Objects.requireNonNull(status);
        this.createdAt = Objects.requireNonNull(createdAt);
        this.updatedAt = Objects.requireNonNull(updatedAt);
        this.submittedAt = submittedAt;
        this.closedAt = closedAt;
        this.evaluation = evaluation;
        this.attachments = new ArrayList<>(attachments);
    }

    public static DegreeChangeRequest draft(UserId account, Register register, DegreeCourseId origin, Form form, Instant now) {
        return new DegreeChangeRequest(
            UUID.randomUUID(), account, register, origin, form, DegreeChangeStatus.DRAFT, now, now, null, null, null, List.of());
    }

    public static DegreeChangeRequest restore(
        UUID id, UserId account, Register register, DegreeCourseId origin, Form form, DegreeChangeStatus status,
        Instant createdAt, Instant updatedAt, Instant submittedAt, Instant closedAt, Evaluation evaluation,
        List<Attachment> attachments
    ) {
        return new DegreeChangeRequest(
            id, account, register, origin, form, status, createdAt, updatedAt, submittedAt, closedAt, evaluation, attachments);
    }

    public void edit(Form newForm, Instant now) {
        require(Action.EDIT);
        this.form = Objects.requireNonNull(newForm);
        this.updatedAt = now;
    }

    public void attach(Attachment attachment, Instant now) {
        require(Action.ATTACH);
        if (attachments.size() >= MAX_ATTACHMENTS)
            throw new AttachmentRejectedException("A request may have at most " + MAX_ATTACHMENTS + " attachments.");
        attachments.add(attachment);
        this.updatedAt = now;
    }

    public void detach(UUID attachment, Instant now) {
        require(Action.ATTACH);
        attachments.remove(attachment(attachment));
        this.updatedAt = now;
    }

    public void submit(Instant now) {
        require(Action.SUBMIT);
        if (form.motivation() == null) throw new DomainValidationException("The reasons of the request are missing.");
        this.status = DegreeChangeStatus.SUBMITTED;
        this.submittedAt = now;
        this.updatedAt = now;
    }

    public void withdraw(Instant now) {
        require(Action.WITHDRAW);
        this.status = DegreeChangeStatus.WITHDRAWN;
        this.closedAt = now;
        this.updatedAt = now;
    }

    /** The student moves: from now on the request is history. */
    public void confirm(Instant now) {
        require(Action.CONFIRM);
        if (!now.isBefore(getConfirmBy().orElseThrow()))
            throw new StateConflictException("The time to confirm this request is over.");
        this.status = DegreeChangeStatus.CONFIRMED;
        this.closedAt = now;
        this.updatedAt = now;
    }

    /** The professor accepts: the student will decide whether to move, knowing what is recognised. */
    public void accept(UserId professor, int entryYear, String note, List<Recognition> recognitions, Instant now) {
        evaluate(DegreeChangeStatus.ACCEPTED, new Evaluation(professor, now, Form.trimmed(note), entryYear, recognitions));
    }

    public void reject(UserId professor, String reasons, Instant now) {
        String note = Form.trimmed(reasons);
        if (note == null) throw new DomainValidationException("The reasons of the refusal are missing.");
        evaluate(DegreeChangeStatus.REJECTED, new Evaluation(professor, now, note, null, List.of()));
        this.closedAt = now;
    }

    private void evaluate(DegreeChangeStatus answer, Evaluation given) {
        if (!awaitsEvaluation()) throw notNow();
        if (given.evaluator().equals(account)) throw new ConflictOfInterestException("Nobody evaluates their own request.");
        Form.checkLength(given.note(), "note");
        this.status = answer;
        this.evaluation = given;
        this.updatedAt = given.at();
    }

    public boolean awaitsEvaluation() {
        return status == DegreeChangeStatus.SUBMITTED;
    }

    /** A draft is deleted, a submitted request is withdrawn and stays among the student's. */
    public void requireDeletable() {
        require(Action.DELETE);
    }

    /** What the student may do now. */
    public Set<Action> actions() {
        return switch (status) {
            case DRAFT -> EnumSet.of(Action.EDIT, Action.DELETE, Action.SUBMIT, Action.ATTACH);
            case SUBMITTED -> EnumSet.of(Action.WITHDRAW);
            case ACCEPTED -> EnumSet.of(Action.CONFIRM, Action.WITHDRAW);
            default -> EnumSet.noneOf(Action.class);
        };
    }

    private void require(Action action) {
        if (!actions().contains(action)) throw notNow();
    }

    private StateConflictException notNow() {
        return new StateConflictException("Not possible on a request in the state %s.".formatted(status));
    }

    public Attachment attachment(UUID attachmentId) {
        return attachments.stream()
            .filter(attachment -> attachment.id().equals(attachmentId))
            .findFirst()
            .orElseThrow(() -> new NoSuchElementException("Attachment not found."));
    }

    public UUID getId() { return id; }
    public UserId getAccount() { return account; }
    /** The career to leave. */
    public Register getRegister() { return register; }
    public DegreeCourseId getOrigin() { return origin; }
    public Form getForm() { return form; }
    public DegreeChangeStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Optional<Instant> getSubmittedAt() { return Optional.ofNullable(submittedAt); }
    public Optional<Instant> getClosedAt() { return Optional.ofNullable(closedAt); }
    /** The professor's answer, once there is one. */
    public Optional<Evaluation> getEvaluation() { return Optional.ofNullable(evaluation); }
    /** Until when an accepted request can be confirmed, empty in the other states. */
    public Optional<Instant> getConfirmBy() {
        return status == DegreeChangeStatus.ACCEPTED ? Optional.of(evaluation.at().plus(CONFIRMATION_TIME)) : Optional.empty();
    }
    public List<Attachment> getAttachments() { return List.copyOf(attachments); }
}
