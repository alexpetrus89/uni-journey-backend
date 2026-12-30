package com.alex.unijourneybackend.modules.degree_change.domain.enums;

/**
 * The life of a request to change degree course:
 * <pre>
 *   DRAFT -> SUBMITTED -> ACCEPTED -> CONFIRMED
 *                |            \-> EXPIRED
 *                |-> REJECTED
 *                \-> WITHDRAWN
 * </pre>
 * This version writes the first two and WITHDRAWN; it already knows the others, so that it can read the requests of
 * the next one after a way back.
 */
public enum DegreeChangeStatus {

    /** Being written: only the student sees it. */
    DRAFT(true),
    /** Waiting for the professor: no longer changes. */
    SUBMITTED(true),
    /** Accepted by the professor, waiting for the student to confirm. */
    ACCEPTED(true),
    REJECTED(false),
    WITHDRAWN(false),
    /** The student has moved to the new degree course. */
    CONFIRMED(false),
    /** Accepted, but never confirmed. */
    EXPIRED(false);

    private final boolean open;

    DegreeChangeStatus(boolean open) {
        this.open = open;
    }

    /** An open request keeps the student from writing another. */
    public boolean isOpen() { return open; }
}
