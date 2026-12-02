package com.alex.unijourneybackend.common.domain.exception;

public class TooManyRequestsException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public TooManyRequestsException(String message) {
        super(ErrorCode.TOO_MANY_REQUESTS, message);
    }


}
