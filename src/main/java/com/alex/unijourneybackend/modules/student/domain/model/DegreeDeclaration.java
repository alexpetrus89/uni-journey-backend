package com.alex.unijourneybackend.modules.student.domain.model;

import java.time.Instant;
import java.util.Objects;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.student.domain.enums.DeclarationStatus;
import com.alex.unijourneybackend.modules.user.domain.valueobject.ExternalDegree;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * The bachelor's degree of another university a student declares to enter a master's degree course. The enrollment is
 * conditional ("con riserva"): the career exists at once, but no exam is booked and no degree awarded before the
 * administration has verified it. Immutable: each step gives a new one.
 *
 * @param reasons  why it was rejected, null otherwise
 * @param version  of the row: who decides decides on what they have read
 */
public record DegreeDeclaration(
    UserId account, ExternalDegree degree, DeclarationStatus status, String reasons, Instant declaredAt, Instant decidedAt, long version
) {

    public static final int REASONS_MAX_LENGTH = 1000;

    public DegreeDeclaration {
        Objects.requireNonNull(account, "account must not be null");
        Objects.requireNonNull(degree, "degree must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(declaredAt, "declaredAt must not be null");
    }

    public static DegreeDeclaration of(UserId account, ExternalDegree degree, Instant now) {
        return new DegreeDeclaration(account, degree, DeclarationStatus.DECLARED, null, now, null, 0);
    }

    /** Until it is verified the student may change it: what was written before is replaced, and waits for an answer. */
    public DegreeDeclaration correct(ExternalDegree corrected, Instant now) {
        if (!canBeCorrected()) throw new StateConflictException("The degree has already been verified.");
        return new DegreeDeclaration(account, corrected, DeclarationStatus.DECLARED, null, now, null, version);
    }

    public DegreeDeclaration verify(Instant now) {
        requireWaiting();
        return new DegreeDeclaration(account, degree, DeclarationStatus.VERIFIED, null, declaredAt, now, version);
    }

    public DegreeDeclaration reject(String why, Instant now) {
        requireWaiting();
        Guard.hasText(why, "The reasons are mandatory.");
        Guard.isTrue(why.strip().length() <= REASONS_MAX_LENGTH, "The reasons must be at most " + REASONS_MAX_LENGTH + " characters.");
        return new DegreeDeclaration(account, degree, DeclarationStatus.REJECTED, why.strip(), declaredAt, now, version);
    }

    public boolean canBeCorrected() { return status != DeclarationStatus.VERIFIED; }

    public boolean isWaiting() { return status == DeclarationStatus.DECLARED; }

    private void requireWaiting() {
        if (!isWaiting()) throw new StateConflictException("This degree has already had an answer.");
    }
}
