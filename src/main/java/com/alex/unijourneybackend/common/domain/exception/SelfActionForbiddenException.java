package com.alex.unijourneybackend.common.domain.exception;

/** 403: an administrator acting on their own account through the admin endpoints. */
public class SelfActionForbiddenException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public SelfActionForbiddenException() {
        super(ErrorCode.SELF_ACTION_FORBIDDEN, "Administrators cannot change their own account through the account management endpoints.");
    }


}
