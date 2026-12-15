package com.alex.unijourneybackend.infrastructure.web.filter;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.HexFormat;

import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Gives every request one correlation id, and it is the trace id of OpenTelemetry (Micrometer
 * Tracing): 32 hex characters, the same value that Micrometer puts in the MDC, that the log lines
 * carry ({@code [%X{traceId}]}) and that Tempo stores. It goes into the response header
 * {@value #HEADER} and into the {@code traceId} of the ProblemDetails, so the reference an error
 * shows to the user (and the frontend sends back to {@code /client-errors}) opens the trace in
 * Grafana and finds its log lines.
 *
 * <p>The filter runs right after Spring's HTTP observation filter (which opens the request's span,
 * order {@code HIGHEST_PRECEDENCE + 1}) and before Spring Security. A caller that wants to continue
 * its own trace sends a W3C {@code traceparent} header: the tracer picks it up. An incoming
 * {@value #HEADER} is not reused any more: a free-form id would not exist in Tempo.
 *
 * <p>Without a current span (tracing off, unit tests) a random id of the same shape is generated,
 * so log parsing (Alloy expects {@code [0-9a-f]*}) and the frontend see one format only. The error
 * dispatch ({@code /error}) reuses the id of the original request.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 2)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Request-Id";
    public static final String MDC_KEY = "traceId";
    public static final String REQUEST_ATTRIBUTE = CorrelationIdFilter.class.getName() + ".traceId";

    private static final SecureRandom RANDOM = new SecureRandom();

    private final ObjectProvider<Tracer> tracer;

    @Autowired
    public CorrelationIdFilter(ObjectProvider<Tracer> tracer) {
        this.tracer = tracer;
    }

    /** No tracer: every request gets a generated id (unit tests, standalone MockMvc). */
    public CorrelationIdFilter() {
        this(null);
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain chain
    ) throws ServletException, IOException {

        String traceId = resolve(request);
        request.setAttribute(REQUEST_ATTRIBUTE, traceId);
        response.setHeader(HEADER, traceId);
        // Inside the span's scope Micrometer has already put this same value; this covers the
        // lines written outside it (and the case without tracing).
        MDC.put(MDC_KEY, traceId);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_KEY);
        }
    }

    /** The error dispatch (/error) must carry the trace id in the MDC too. */
    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        return false;
    }

    private String resolve(HttpServletRequest request) {
        if (request.getAttribute(REQUEST_ATTRIBUTE) instanceof String existing)
            return existing;
        String current = currentSpanTraceId();
        return current != null ? current : newTraceId();
    }

    private String currentSpanTraceId() {
        Tracer available = tracer == null ? null : tracer.getIfAvailable();
        Span span = available == null ? null : available.currentSpan();
        String id = span == null ? null : span.context().traceId();
        return id == null || id.isBlank() ? null : id;
    }

    /** Same shape as a W3C trace id: 16 random bytes, lowercase hex. */
    static String newTraceId() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    /** traceId della richiesta corrente, se disponibile. */
    public static String currentTraceId(HttpServletRequest request) {
        Object attribute = request == null ? null : request.getAttribute(REQUEST_ATTRIBUTE);
        if (attribute instanceof String id)
            return id;
        return MDC.get(MDC_KEY);
    }
}
