package com.alex.unijourneybackend.modules.examination_outcome.domain.model;

import java.util.Objects;

import com.alex.unijourneybackend.common.domain.exception.ResourceOwnershipException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.validation.guard.Guard;
import com.alex.unijourneybackend.modules.examination.domain.model.Examination;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

public final class ExaminationOutcome {

    public static final int MESSAGE_MAX_LENGTH = 255;
    private static final String ALREADY_RESOLVED = "This outcome has already been resolved.";

    private final Long id; // null finché l'esito non è persistito
    private final Long appealId;
    private final Register register; // snapshot della matricola
    private boolean present;
    private int grade;
    private boolean withHonors;
    private boolean graded; // il professore ha registrato il risultato
    private boolean resolved; // lo studente ha chiuso la decisione (colonna "accepted")
    private String message;

    private ExaminationOutcome(
        Long id,
        Long appealId,
        Register register,
        boolean present,
        int grade,
        boolean withHonors,
        boolean graded,
        boolean resolved,
        String message
    ) {
        this.id = id;
        this.appealId = Objects.requireNonNull(appealId, "appealId must not be null");
        this.register = Objects.requireNonNull(register, "register must not be null");
        this.present = present;
        this.grade = grade;
        this.withHonors = withHonors;
        this.graded = graded;
        this.resolved = resolved;
        this.message = message;
    }

    /** Esito in attesa di valutazione. */
    public static ExaminationOutcome pending(Long appealId, Register register) {
        return new ExaminationOutcome(null, appealId, register, false, 0, false, false, false, null);
    }

    /** Esito già valutato. */
    public static ExaminationOutcome graded(Long appealId, Register register, boolean present, int grade, boolean withHonors) {
        ExaminationOutcome outcome = pending(appealId, register);
        outcome.recordResult(present, grade, withHonors);
        return outcome;
    }

    public static ExaminationOutcome restore(
        Long id,
        Long appealId,
        Register register,
        boolean present,
        int grade,
        boolean withHonors,
        boolean graded,
        boolean resolved,
        String message
    ) {
        return new ExaminationOutcome(id, appealId, register, present, grade, withHonors, graded, resolved, message);
    }

    // ----- comandi
    /** Il professore registra il risultato: presenza, voto e lode vanno sempre insieme. */
    public void recordResult(boolean present, int grade, boolean withHonors) {
        if (resolved) throw new StateConflictException(ALREADY_RESOLVED);
        Guard.isTrue(grade >= 0 && grade <= Examination.MAX_GRADE, "Grade must be between 0 and 30");
        Guard.isTrue(present || (grade == 0 && !withHonors), "An absent student cannot have a grade");
        Guard.isTrue(!withHonors || grade == Examination.MAX_GRADE, "Honors can only be awarded with the maximum grade");
        this.present = present;
        this.grade = grade;
        this.withHonors = withHonors;
        this.graded = true;
    }

    /** Lo studente chiude l'esito (accettandolo, rifiutandolo o prendendone atto). */
    public void resolve(String message) {
        assertGraded();
        if (resolved) throw new StateConflictException(ALREADY_RESOLVED);
        this.message = validateMessage(message);
        this.resolved = true;
    }

    // ----- regole
    public boolean isPassing() { return present && grade >= Examination.MIN_GRADE; }

    /** The student can still close it (accept, refuse or acknowledge). */
    public boolean isAwaitingDecision() { return graded && !resolved; }

    /** The student can register it in the booklet. */
    public boolean canBeAccepted() { return isAwaitingDecision() && isPassing(); }

    /** The professor can still (re)grade it. */
    public boolean canBeRegraded() { return !resolved; }

    public void assertOwnedBy(Register student) {
        if (!register.equals(student))
            throw new ResourceOwnershipException("This outcome does not belong to the authenticated student");
    }

    public void assertCanBeAccepted() {
        assertGraded();
        if (resolved) throw new StateConflictException(ALREADY_RESOLVED);
        if (!isPassing()) throw new StateConflictException("Only a passing grade (>= 18) can be accepted.");
    }

    private void assertGraded() {
        if (!graded) throw new StateConflictException("This outcome has not been graded yet.");
    }

    private static String validateMessage(String message) {
        if (message == null) return null;
        String trimmed = message.trim();
        Guard.isTrue(trimmed.length() <= MESSAGE_MAX_LENGTH, "message must be at most " + MESSAGE_MAX_LENGTH + " characters");
        return trimmed;
    }

    public Long getId() { return id; }
    public Long getAppealId() { return appealId; }
    public Register getRegister() { return register; }
    public boolean isPresent() { return present; }
    public int getGrade() { return grade; }
    public boolean isWithHonors() { return withHonors; }
    public boolean isGraded() { return graded; }
    public boolean isResolved() { return resolved; }
    public String getMessage() { return message; }

    @Override public boolean equals(Object o) {
        return this == o || (o instanceof ExaminationOutcome e && id != null && id.equals(e.id));
    }
    @Override public int hashCode() { return Objects.hashCode(id); }


}