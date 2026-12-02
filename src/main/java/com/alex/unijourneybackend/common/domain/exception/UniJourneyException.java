package com.alex.unijourneybackend.common.domain.exception;

import java.util.Map;
import java.util.Objects;

/**
 * Base di tutte le eccezioni applicative con un significato per il client. Ogni sottoclasse
 * dichiara un {@link ErrorCode}: l'handler globale ne ricava status, tipo e titolo senza bisogno
 * di un {@code @ExceptionHandler} dedicato.
 *
 * <p>Contratto: il messaggio di un'eccezione la cui categoria espone il dettaglio
 * ({@link ErrorCategory#exposeDetail()}) arriva al client cosi' com'e', quindi va scritto per
 * l'utente e non deve contenere dati interni.
 */
public abstract class UniJourneyException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient ErrorCode code;
    private final transient Map<String, String> fieldErrors;

    protected UniJourneyException(ErrorCode code, String message) {
        this(code, message, Map.of(), null);
    }

    protected UniJourneyException(ErrorCode code, String message, Throwable cause) {
        this(code, message, Map.of(), cause);
    }

    protected UniJourneyException(ErrorCode code, String message, Map<String, String> fieldErrors, Throwable cause) {
        super(message, cause);
        this.code = Objects.requireNonNull(code, "code must not be null");
        this.fieldErrors = fieldErrors == null ? Map.of() : Map.copyOf(fieldErrors);
    }

    public ErrorCode getCode() {
        return code;
    }

    /** Errori per campo (chiave = nome del campo nel payload), vuota se l'errore non e' di un campo. */
    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }


}
