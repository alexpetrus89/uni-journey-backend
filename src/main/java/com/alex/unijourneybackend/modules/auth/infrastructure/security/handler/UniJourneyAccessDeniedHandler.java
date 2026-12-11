package com.alex.unijourneybackend.modules.auth.infrastructure.security.handler;

import java.io.IOException;

import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.infrastructure.web.error.ErrorHttpMapping;
import com.alex.unijourneybackend.infrastructure.web.error.ErrorLogger;
import com.alex.unijourneybackend.infrastructure.web.error.ProblemDetailFactory;
import com.alex.unijourneybackend.infrastructure.web.error.ProblemDetailResponseWriter;
import com.alex.unijourneybackend.infrastructure.web.filter.CorrelationIdFilter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 403 prodotti dalla filter chain (autorizzazione per URL, token CSRF mancante o non valido).
 * Risponde con lo stesso ProblemDetail del controller advice; il motivo resta nel log.
 */
@Component
public class UniJourneyAccessDeniedHandler implements AccessDeniedHandler {

    private final ProblemDetailFactory problems;
    private final ProblemDetailResponseWriter writer;
    private final ErrorLogger errorLogger;

    public UniJourneyAccessDeniedHandler(ProblemDetailFactory problems, ProblemDetailResponseWriter writer, ErrorLogger errorLogger) {
        this.problems = problems;
        this.writer = writer;
        this.errorLogger = errorLogger;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex) throws IOException {
        ErrorCode code = ex instanceof CsrfException ? ErrorCode.CSRF_TOKEN_INVALID : ErrorCode.ACCESS_DENIED;

        ProblemDetail problem = problems.create(code, code.title(), request.getRequestURI(), CorrelationIdFilter.currentTraceId(request));
        errorLogger.log(ex, ErrorHttpMapping.statusOf(code), code, request.getMethod(), request.getRequestURI());
        writer.write(response, problem);
    }


}
