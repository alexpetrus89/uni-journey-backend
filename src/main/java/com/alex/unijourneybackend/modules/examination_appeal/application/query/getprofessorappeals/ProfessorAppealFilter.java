package com.alex.unijourneybackend.modules.examination_appeal.application.query.getprofessorappeals;

/** Which of a professor's appeals to list. */
public enum ProfessorAppealFilter {
    /** Scheduled after today, soonest first. */
    UPCOMING,
    /** From today backwards with at least one booked student, most recent first. */
    TO_GRADE,
    /** Every appeal, most recent first. */
    ALL
}
