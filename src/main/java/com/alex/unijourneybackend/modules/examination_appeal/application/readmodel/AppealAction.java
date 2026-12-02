package com.alex.unijourneybackend.modules.examination_appeal.application.readmodel;

/**
 * What the current viewer may do with an appeal right now. Decided here, from the domain rules
 * (ExaminationAppeal#isBookable, #isCancellable, #isGradable, #hasBookings); the web layer only
 * translates each action into a hypermedia link.
 */
public enum AppealAction {
    /** Student: book the appeal. */
    BOOK,
    /** Student: cancel an existing booking. */
    CANCEL_BOOKING,
    /** Professor: delete the appeal (no booked students). */
    DELETE,
    /** Professor: open the report and record the results. */
    RECORD_OUTCOMES
}
