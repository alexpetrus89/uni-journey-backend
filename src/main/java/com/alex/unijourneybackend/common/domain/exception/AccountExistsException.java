package com.alex.unijourneybackend.common.domain.exception;

/** 409: public registration with the e-mail or tax code of an existing active account. */
public class AccountExistsException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public static final String MESSAGE =
        "You already have an account: sign in and add the profile from your account menu.";


    public AccountExistsException() {
        super(ErrorCode.ACCOUNT_EXISTS, MESSAGE);
    }


}
