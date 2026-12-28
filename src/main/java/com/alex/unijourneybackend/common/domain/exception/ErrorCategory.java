package com.alex.unijourneybackend.common.domain.exception;

/**
 * Famiglia di un errore applicativo. Il dominio dichiara solo la categoria; la traduzione in
 * status HTTP vive nell'adapter web ({@code ErrorHttpMapping}), cosi' il dominio resta libero
 * da concetti di trasporto.
 */
public enum ErrorCategory {

    /** Input sintatticamente o formalmente non valido. */
    VALIDATION(true),
    /** Input valido ma vietato da una regola di business. */
    BUSINESS_RULE(true),
    /** Utente non autenticato. */
    UNAUTHENTICATED(false),
    /** Accesso vietato. */
    FORBIDDEN(false),
    /** Risorsa non trovata. */
    NOT_FOUND(true),
    /** Conflitto con lo stato corrente (duplicati, transizioni non ammesse). */
    CONFLICT(true),
    /** Limite di frequenza superato. */
    RATE_LIMITED(true),
    /** Errore a livello di protocollo HTTP (metodo, media type...): lo status lo decide l'eccezione. */
    PROTOCOL(true),
    /** Errore di un sistema esterno chiamato da noi. */
    UPSTREAM(false),
    /** Risorsa interna temporaneamente non disponibile (DB, broker). */
    UNAVAILABLE(false),
    /** Errore interno del server. */
    INTERNAL(false);

    private final boolean exposeDetail;

    ErrorCategory(boolean exposeDetail) {
        this.exposeDetail = exposeDetail;
    }

    /**
     * Se il messaggio dell'eccezione puo' arrivare al client. Per autenticazione, autorizzazione
     * ed errori interni si risponde solo con il titolo generico del codice.
     */
    public boolean exposeDetail() {
        return exposeDetail;
    }


}
