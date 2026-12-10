package com.alex.unijourneybackend.modules.student.application.readmodel;

/** What may be done with the careers of a student, from the career rules; the web layer makes them links. */
public enum CareerAction {
    /** The student can enroll in a master degree course (a bachelor completed, nothing active). */
    ENROLL,
    /** The administrator can award the degree of the current career (every plan course passed). */
    GRADUATE
}
