package com.alex.unijourneybackend.common.domain.exception;

public class StateConflictException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public StateConflictException(String message) {
        super(ErrorCode.STATE_CONFLICT, message);
    }


}
