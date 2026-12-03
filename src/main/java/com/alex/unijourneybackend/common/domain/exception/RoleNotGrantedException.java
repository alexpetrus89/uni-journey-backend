package com.alex.unijourneybackend.common.domain.exception;

/** 403: the account cannot act with a role it does not have. */
public class RoleNotGrantedException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public RoleNotGrantedException(String role) {
        super(ErrorCode.ROLE_NOT_GRANTED, "The account does not have the role " + role + ".");
    }


}
