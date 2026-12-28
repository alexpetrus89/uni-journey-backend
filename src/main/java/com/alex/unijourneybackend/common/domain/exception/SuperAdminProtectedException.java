package com.alex.unijourneybackend.common.domain.exception;

/** An operation the super admin's profile does not allow: removal, or a change of his permissions. */
public class SuperAdminProtectedException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public SuperAdminProtectedException() {
        super(ErrorCode.SUPER_ADMIN_PROTECTED, ErrorCode.SUPER_ADMIN_PROTECTED.title());
    }


}
