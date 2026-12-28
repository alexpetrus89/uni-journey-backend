package com.alex.unijourneybackend.common.domain.exception;

/**
 * Login with the right password once it has expired. Unlike {@link InvalidCredentialsException}
 * this reveals nothing to someone who doesn't know the password: Spring Security checks the
 * expiry only after the password matched.
 */
public class PasswordExpiredException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public PasswordExpiredException(Throwable cause) {
        super(ErrorCode.PASSWORD_EXPIRED, ErrorCode.PASSWORD_EXPIRED.title(), cause);
    }


}
