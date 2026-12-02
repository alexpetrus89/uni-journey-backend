package com.alex.unijourneybackend.common.domain.exception;

/** Il ruolo richiesto non puo' essere ottenuto con la registrazione pubblica (es. ADMIN). */
public class SelfRegistrationNotAllowedException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public SelfRegistrationNotAllowedException(String role) {
        super(ErrorCode.SELF_REGISTRATION_NOT_ALLOWED, "Public registration is not allowed for role " + role);
    }


}
