package com.alex.unijourneybackend.infrastructure.web.error;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;

import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;

/**
 * Costruisce e completa i ProblemDetail (RFC 9457) dell'API. Tutte le risposte d'errore, dal
 * controller advice, dalla security e da /error, passano da qui e hanno quindi la stessa forma:
 *
 * <pre>
 * {
 *   "type": "urn:unijourney:problem:username-taken",
 *   "title": "Username already taken",
 *   "status": 409,
 *   "detail": "Username 'mario@example.com' is already taken by another user",
 *   "instance": "/api/v1/registration",
 *   "code": "USERNAME_TAKEN",
 *   "traceId": "6f1c...",
 *   "timestamp": "2026-11-30T12:00:00Z",
 *   "errors": { "username": "..." }
 * }
 * </pre>
 */
@Component
public class ProblemDetailFactory {

    public static final String TYPE_PREFIX = "urn:unijourney:problem:";
    public static final String CODE = "code";
    public static final String TRACE_ID = "traceId";
    public static final String TIMESTAMP = "timestamp";
    public static final String ERRORS = "errors";

    private final Clock clock;

    public ProblemDetailFactory(Clock clock) {
        this.clock = clock;
    }

    public ProblemDetail create(ErrorCode code, HttpStatusCode status, String detail, String path, String traceId) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail != null ? detail : code.title());
        return complete(problem, code, path, traceId);
    }

    public ProblemDetail create(ErrorCode code, String detail, String path, String traceId) {
        return create(code, ErrorHttpMapping.statusOf(code), detail, path, traceId);
    }

    /**
     * Aggiunge a un ProblemDetail (anche creato da Spring) i campi comuni, senza sovrascrivere
     * quelli gia' impostati da un handler piu' specifico.
     */
    public ProblemDetail complete(ProblemDetail problem, ErrorCode code, String path, String traceId) {
        Map<String, Object> properties = problem.getProperties();
        if (properties == null || !properties.containsKey(CODE)) {
            problem.setType(URI.create(TYPE_PREFIX + code.slug()));
            problem.setTitle(code.title());
            problem.setProperty(CODE, code.name());
        }
        if (problem.getInstance() == null && path != null)
            problem.setInstance(URI.create(path));
        if (traceId != null)
            problem.setProperty(TRACE_ID, traceId);
        problem.setProperty(TIMESTAMP, Instant.now(clock).toString());
        return problem;
    }

    public static void addFieldErrors(ProblemDetail problem, Map<String, String> errors) {
        if (errors != null && !errors.isEmpty())
            problem.setProperty(ERRORS, errors);
    }


}
