package com.alex.unijourneybackend.modules.student.domain.enums;

/** State of a student career. */
public enum CareerStatus {

    /** Enrolled: the student books appeals, takes exams and changes the study plan. */
    ACTIVE,

    /** Degree awarded: the career is closed, its booklet stays readable. */
    GRADUATED,

    /** Left for another degree course: closed without a degree, its booklet stays readable. */
    TRANSFERRED
}
