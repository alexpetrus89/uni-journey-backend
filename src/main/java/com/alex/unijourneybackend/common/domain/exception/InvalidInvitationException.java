package com.alex.unijourneybackend.common.domain.exception;

import java.util.Map;

/**
 * Codice d'invito inesistente, scaduto, gia' usato o emesso per un altro indirizzo. Un solo
 * messaggio per tutti i casi: non si rivela quali codici esistono.
 */
public class InvalidInvitationException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    private static final String MESSAGE = "Invalid or expired invitation code";

    public InvalidInvitationException() {
        super(ErrorCode.INVALID_INVITATION, MESSAGE, Map.of("invitationCode", MESSAGE), null);
    }


}
