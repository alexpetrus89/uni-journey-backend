package com.alex.unijourneybackend.common.domain.exception;

/** Regola di business violata (422). Le sottoclassi possono dichiarare un codice piu' specifico. */
public class BusinessException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public BusinessException(String message) {
        super(ErrorCode.BUSINESS_RULE_VIOLATION, message);
    }

    public BusinessException(String message, Throwable cause) {
        super(ErrorCode.BUSINESS_RULE_VIOLATION, message, cause);
    }

    protected BusinessException(ErrorCode code, String message) {
        super(code, message);
    }


}
