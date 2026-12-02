package com.alex.unijourneybackend.common.domain.exception;

/** Dati persistiti incoerenti con il dominio: bug o corruzione, mai colpa del client (500). */
public class InvalidDomainStateException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public InvalidDomainStateException(String message) {
        super(ErrorCode.CORRUPTED_STATE, message);
    }

    public InvalidDomainStateException(String message, Throwable cause) {
        super(ErrorCode.CORRUPTED_STATE, message, cause);
    }


}
