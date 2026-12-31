package com.alex.unijourneybackend.modules.credit_recognition.domain.enums;


/** The life of a file on the credits already earned: it is opened by the enrollment and answered once. */
public enum CreditRecognitionStatus {

    /** Waits for the professor. */
    OPEN,
    /** At least an exam counts: it is in the booklet. */
    RECOGNIZED,
    /** No exam counts. */
    REJECTED
}
