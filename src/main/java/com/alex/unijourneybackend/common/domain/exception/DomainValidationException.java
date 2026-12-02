package com.alex.unijourneybackend.common.domain.exception;

/**
 * Violazione di un invariante del dominio (value object, aggregati). Estende
 * {@link IllegalArgumentException} per compatibilita' con il codice che gia' la cattura come tale;
 * l'handler globale la distingue da una IllegalArgumentException qualsiasi e ne espone il messaggio.
 */
public class DomainValidationException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    public DomainValidationException(String message) {
        super(message);
    }

    public DomainValidationException(String message, Throwable cause) {
        super(message, cause);
    }


}
