package com.alex.unijourneybackend.infrastructure.web.filter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Assegna a ogni richiesta un identificativo di correlazione: lo mette nell'MDC (quindi in ogni
 * riga di log), nell'header di risposta {@value #HEADER} e nei ProblemDetail ({@code traceId}).
 * Un id in ingresso valido (es. dal gateway) viene riusato; altrimenti se ne genera uno.
 *
 * <p>Gira prima di Spring Security e anche sul dispatch d'errore ({@code /error}), riusando
 * lo stesso id: cosi' anche le risposte prodotte da {@code sendError} restano correlate.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Request-Id";
    public static final String MDC_KEY = "traceId";
    public static final String REQUEST_ATTRIBUTE = CorrelationIdFilter.class.getName() + ".traceId";

    /** Solo caratteri sicuri e lunghezza limitata: l'header arriva dal client e finisce nei log. */
    private static final Pattern VALID_ID = Pattern.compile("^[A-Za-z0-9._-]{8,64}$");

    @Override
    protected void doFilterInternal(
        @NonNull HttpServletRequest request,
        @NonNull HttpServletResponse response,
        @NonNull FilterChain chain
    ) throws ServletException, IOException {

        String traceId = resolve(request);
        request.setAttribute(REQUEST_ATTRIBUTE, traceId);
        response.setHeader(HEADER, traceId);
        MDC.put(MDC_KEY, traceId);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_KEY);
        }
    }

    /** Anche il dispatch verso /error deve avere il traceId nell'MDC. */
    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        return false;
    }

    private static String resolve(HttpServletRequest request) {
        if (request.getAttribute(REQUEST_ATTRIBUTE) instanceof String existing)
            return existing;
        String incoming = request.getHeader(HEADER);
        return incoming != null && VALID_ID.matcher(incoming).matches()
            ? incoming
            : UUID.randomUUID().toString();
    }

    /** traceId della richiesta corrente, se disponibile. */
    public static String currentTraceId(HttpServletRequest request) {
        Object attribute = request == null ? null : request.getAttribute(REQUEST_ATTRIBUTE);
        if (attribute instanceof String id)
            return id;
        return MDC.get(MDC_KEY);
    }
}
