package com.alex.unijourneybackend.infrastructure.web.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;

/**
 * Politica di log degli errori HTTP, in un solo posto. Il traceId arriva dall'MDC
 * ({@code CorrelationIdFilter}), quindi non va ripetuto nel messaggio.
 *
 * <ul>
 *   <li>5xx: ERROR con stack trace, sono guasti nostri o di un sistema esterno;</li>
 *   <li>401/403 e richieste rifiutate per un motivo generico: WARN senza stack, utili per audit;</li>
 *   <li>altri 4xx: DEBUG, sono errori del client e in produzione sarebbero solo rumore.</li>
 * </ul>
 */
@Component
public class ErrorLogger {

    private static final Logger log = LoggerFactory.getLogger("com.alex.unijourneybackend.http.errors");

    public void log(Throwable ex, HttpStatusCode status, ErrorCode code, String method, String path) {
        String reason = ex == null ? "-" : ex.getClass().getSimpleName() + ": " + ex.getMessage();

        if (status.is5xxServerError())
            log.error("{} {} -> {} {} ({})", method, path, status.value(), code, reason, ex);
        else if (status.value() == 401 || status.value() == 403 || code == ErrorCode.INVALID_REQUEST)
            log.warn("{} {} -> {} {} ({})", method, path, status.value(), code, reason);
        else if (log.isDebugEnabled())
            log.debug("{} {} -> {} {} ({})", method, path, status.value(), code, reason);
    }


}
