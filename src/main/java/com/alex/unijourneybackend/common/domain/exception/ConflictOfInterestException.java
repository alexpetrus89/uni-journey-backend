package com.alex.unijourneybackend.common.domain.exception;

/** 409: a professor who is also a student would act on their own studies (see the conflict-of-interest rules). */
public class ConflictOfInterestException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public ConflictOfInterestException(String message) {
        super(ErrorCode.CONFLICT_OF_INTEREST, message);
    }


}
