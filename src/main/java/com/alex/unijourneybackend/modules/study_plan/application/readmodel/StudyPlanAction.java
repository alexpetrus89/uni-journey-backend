package com.alex.unijourneybackend.modules.study_plan.application.readmodel;

/** What the student may do with a course, from the study plan rules; the web layer makes them links. */
public enum StudyPlanAction {
    /** A course of the plan that can be replaced (not mandatory). */
    REPLACE,
    /** A candidate that can take the place of the course being replaced (same CFU, not in the plan). */
    SWAP_IN
}
