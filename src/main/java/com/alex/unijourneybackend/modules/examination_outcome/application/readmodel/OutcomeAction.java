package com.alex.unijourneybackend.modules.examination_outcome.application.readmodel;

/** What the current viewer may do with an outcome now; the web layer turns each into a link. */
public enum OutcomeAction {
    /** Student: register a passing grade in the booklet. */
    ACCEPT,
    /** Student: close the outcome without registering it (refuse / acknowledge). */
    RESOLVE,
    /** Professor: record or correct the result. */
    RECORD
}
