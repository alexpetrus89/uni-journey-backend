package com.alex.unijourneybackend.common.domain.exception;

/** 409: the account already has a profile for this role. */
public class ProfileExistsException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public ProfileExistsException(String role) {
        super(ErrorCode.PROFILE_EXISTS, "The account already has a " + role + " profile.");
    }


}
