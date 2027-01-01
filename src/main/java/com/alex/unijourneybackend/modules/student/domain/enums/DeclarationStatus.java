package com.alex.unijourneybackend.modules.student.domain.enums;

/** What the university knows of a degree declared by a student. */
public enum DeclarationStatus {
    /** Waiting for the administration to check it with the other university. */
    DECLARED,
    VERIFIED,
    /** Not confirmed: the student can correct it, and it waits again. */
    REJECTED;

    /** Enough to enrol, at least conditionally. */
    public boolean opensMaster() { return this != REJECTED; }
}
