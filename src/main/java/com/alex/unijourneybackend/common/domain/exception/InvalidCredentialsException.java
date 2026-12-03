package com.alex.unijourneybackend.common.domain.exception;

/**
 * Login fallito. Volutamente un solo codice per credenziali errate, account bloccato o
 * disabilitato (la password scaduta ha il suo, vedi {@link PasswordExpiredException}): risposte diverse permetterebbero di enumerare gli username.
 */
public class InvalidCredentialsException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public InvalidCredentialsException(Throwable cause) {
        super(ErrorCode.INVALID_CREDENTIALS, ErrorCode.INVALID_CREDENTIALS.title(), cause);
    }


}
