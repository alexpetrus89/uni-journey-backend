package com.alex.unijourneybackend.modules.credit_recognition.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.alex.unijourneybackend.common.domain.exception.ConflictOfInterestException;
import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.credit_recognition.domain.enums.CreditRecognitionStatus;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * The file on the credits already earned: a student enrolled in a second master that has exams they passed in another. It opens by itself
 * with the enrollment, and a professor of the new degree course says which exams count. One for each career, answered once.
 */
public class CreditRecognition {

    private final UUID id;
    private final UserId account;
    private final Register register;
    private final DegreeCourseId degreeCourse;
    private final Instant openedAt;
    private CreditRecognitionStatus status;
    private CreditEvaluation evaluation;

    private CreditRecognition(
        UUID id, UserId account, Register register, DegreeCourseId degreeCourse, Instant openedAt, CreditRecognitionStatus status,
        CreditEvaluation evaluation
    ) {
        this.id = Objects.requireNonNull(id);
        this.account = Objects.requireNonNull(account);
        this.register = Objects.requireNonNull(register);
        this.degreeCourse = Objects.requireNonNull(degreeCourse);
        this.openedAt = Objects.requireNonNull(openedAt);
        this.status = Objects.requireNonNull(status);
        this.evaluation = evaluation;
        Guard.isTrue((status == CreditRecognitionStatus.OPEN) == (evaluation == null), "Only an open file has no evaluation");
    }

    public static CreditRecognition open(UserId account, Register register, DegreeCourseId degreeCourse, Instant now) {
        return new CreditRecognition(UUID.randomUUID(), account, register, degreeCourse, now, CreditRecognitionStatus.OPEN, null);
    }

    public static CreditRecognition restore(
        UUID id, UserId account, Register register, DegreeCourseId degreeCourse, Instant openedAt, CreditRecognitionStatus status,
        CreditEvaluation evaluation
    ) {
        return new CreditRecognition(id, account, register, degreeCourse, openedAt, status, evaluation);
    }

    public void recognize(UserId professor, String note, List<Recognition> recognitions, Instant now) {
        if (recognitions.isEmpty()) throw new DomainValidationException("Choose at least one exam, or reject.");
        answer(CreditRecognitionStatus.RECOGNIZED, new CreditEvaluation(professor, now, note, recognitions));
    }

    public void reject(UserId professor, String reasons, Instant now) {
        CreditEvaluation given = new CreditEvaluation(professor, now, reasons, List.of());
        if (given.note() == null) throw new DomainValidationException("The reasons of the refusal are missing.");
        answer(CreditRecognitionStatus.REJECTED, given);
    }

    private void answer(CreditRecognitionStatus answer, CreditEvaluation given) {
        if (!isOpen()) throw new StateConflictException("These credits have already been evaluated.");
        if (given.evaluator().equals(account)) throw new ConflictOfInterestException("Nobody evaluates their own credits.");
        this.status = answer;
        this.evaluation = given;
    }

    public boolean isOpen() { return status == CreditRecognitionStatus.OPEN; }
    public UUID getId() { return id; }
    public UserId getAccount() { return account; }
    /** The new career, the one the exams would count in. */
    public Register getRegister() { return register; }
    public DegreeCourseId getDegreeCourse() { return degreeCourse; }
    public Instant getOpenedAt() { return openedAt; }
    public CreditRecognitionStatus getStatus() { return status; }
    /** The professor's answer, once there is one. */
    public Optional<CreditEvaluation> getEvaluation() { return Optional.ofNullable(evaluation); }
}
