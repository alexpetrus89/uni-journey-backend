package com.alex.unijourneybackend.infrastructure.web.filter;

import java.io.IOException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.infrastructure.web.error.ProblemDetailFactory;
import com.alex.unijourneybackend.infrastructure.web.error.ProblemDetailResponseWriter;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Load shedding: past a number of requests in progress, the next one gets a 503 at once.
 *
 * <p>Virtual threads put no limit on the requests in progress. Beyond what the CPU and the database
 * connections can do, each new one only makes all the others wait longer, until most of the work goes
 * into requests that end in a timeout. Refusing the excess, before it costs anything (no session read
 * from Redis, no database connection), keeps the time of the others short: the backend goes on doing as
 * much as it can. By Little's law the limit is also a limit on the time spent inside: requests in
 * progress = requests per second x time of each.
 *
 * <p>Sign-ins have a smaller limit of their own (a bulkhead): BCrypt is slow on purpose, so a crowd at the
 * door must not take the CPU from who is already inside.
 *
 * <p>The 503 carries {@code Retry-After}, which the frontend obeys on a GET; the seconds are drawn at
 * random, otherwise all the refused would come back together. Runs after the HTTP observation and
 * {@link CorrelationIdFilter}, so that a refusal is counted and has its trace id, and before Spring
 * Session. The actuator has its own port, without this filter: health checks and metrics answer under
 * overload too.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 3)
@EnableConfigurationProperties(OverloadProperties.class)
public class OverloadFilter extends OncePerRequestFilter {

    static final String REFUSED = "unijourney.http.refused";
    static final String IN_PROGRESS = "unijourney.http.in.progress";
    static final String SIGN_IN_PATH = "/api/v1/auth/login";
    private static final int MIN_RETRY_SECONDS = 2;
    private static final int MAX_RETRY_SECONDS = 8;

    private final Semaphore requests;
    private final Semaphore signIns;
    private final Counter refusedRequests;
    private final Counter refusedSignIns;
    private final ProblemDetailFactory problems;
    private final ProblemDetailResponseWriter writer;

    public OverloadFilter(
        OverloadProperties limits,
        ProblemDetailFactory problems,
        ProblemDetailResponseWriter writer,
        MeterRegistry registry
    ) {
        this.requests = new Semaphore(limits.maxConcurrentRequests());
        this.signIns = new Semaphore(limits.maxConcurrentSignIns());
        this.problems = problems;
        this.writer = writer;
        this.refusedRequests = refusals("requests", registry);
        this.refusedSignIns = refusals("sign-ins", registry);
        Gauge.builder(IN_PROGRESS, requests, free -> limits.maxConcurrentRequests() - free.availablePermits())
            .description("Requests in progress")
            .register(registry);
    }

    private static Counter refusals(String limit, MeterRegistry registry) {
        return Counter.builder(REFUSED)
            .description("Requests refused at once because too many were in progress")
            .tag("limit", limit)
            .register(registry);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {

        boolean signIn = "POST".equals(request.getMethod()) && SIGN_IN_PATH.equals(request.getRequestURI());
        if (signIn && !signIns.tryAcquire()) {
            refuse(request, response, refusedSignIns);
            return;
        }
        try {
            if (!requests.tryAcquire()) {
                refuse(request, response, refusedRequests);
                return;
            }
            try {
                chain.doFilter(request, response);
            } finally {
                requests.release();
            }
        } finally {
            if (signIn) signIns.release();
        }
    }

    /** No log line for each refusal: under overload they would be one more load. The counter tells. */
    private void refuse(HttpServletRequest request, HttpServletResponse response, Counter refused) throws IOException {
        refused.increment();
        int seconds = ThreadLocalRandom.current().nextInt(MIN_RETRY_SECONDS, MAX_RETRY_SECONDS + 1);
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(seconds));
        writer.write(response, problems.create(ErrorCode.SERVICE_UNAVAILABLE, ErrorCode.SERVICE_UNAVAILABLE.title(),
            request.getRequestURI(), CorrelationIdFilter.currentTraceId(request)));
    }
}
