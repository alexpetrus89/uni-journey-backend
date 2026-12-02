package com.alex.unijourneybackend.common.domain.exception;

/** La risorsa esiste ma non appartiene all'utente corrente (403; il messaggio resta nei log). */
public class ResourceOwnershipException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public ResourceOwnershipException(String message) {
        super(ErrorCode.ACCESS_DENIED, message);
    }


}
