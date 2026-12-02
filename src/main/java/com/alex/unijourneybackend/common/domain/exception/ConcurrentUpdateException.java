package com.alex.unijourneybackend.common.domain.exception;

/**
 * Optimistic-locking conflict: another request modified the resource between read and write
 * ({@code version} column). 409, not retried by {@code @Retryable}: the client reloads the
 * current state and decides whether to repeat the operation.
 */
public class ConcurrentUpdateException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public static final String DEFAULT_MESSAGE =
        "The resource was modified by another request. Reload it and try again.";

    public ConcurrentUpdateException(Throwable cause) {
        super(ErrorCode.CONCURRENT_MODIFICATION, DEFAULT_MESSAGE, cause);
    }


}
