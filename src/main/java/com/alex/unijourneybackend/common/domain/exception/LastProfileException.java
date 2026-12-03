package com.alex.unijourneybackend.common.domain.exception;

/** 409: removing the only profile of an account (the account must be deleted instead). */
public class LastProfileException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public LastProfileException(String role) {
        super(ErrorCode.LAST_PROFILE, "The " + role + " profile is the last one of the account: delete the account instead.");
    }


}
