package com.alex.unijourneybackend.modules.professor_duty.domain.model;

/** What an administrator can entrust to a professor, for one degree course at a time. */
public enum Duty {

    /** Builds, publishes and withdraws the curricula of the degree course. */
    CURRICULA,
    /** Evaluates the requests of the students who ask to move to the degree course. */
    DEGREE_CHANGES,
    /** Evaluates which exams passed before count in the degree course, a student's second master. */
    CREDIT_RECOGNITIONS
}
