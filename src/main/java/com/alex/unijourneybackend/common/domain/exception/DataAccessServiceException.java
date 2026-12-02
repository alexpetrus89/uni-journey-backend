package com.alex.unijourneybackend.common.domain.exception;

/** Guasto della persistenza (503, ritentabile da {@code @Retryable}); il dettaglio resta nei log. */
public class DataAccessServiceException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public DataAccessServiceException(String message) {
        super(ErrorCode.SERVICE_UNAVAILABLE, message);
    }

    public DataAccessServiceException(String message, Throwable cause) {
        super(ErrorCode.SERVICE_UNAVAILABLE, message, cause);
    }


}
