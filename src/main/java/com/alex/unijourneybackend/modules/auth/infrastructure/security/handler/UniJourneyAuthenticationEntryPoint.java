package com.alex.unijourneybackend.modules.auth.infrastructure.security.handler;

import java.io.IOException;

import org.springframework.http.ProblemDetail;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.infrastructure.web.error.ErrorHttpMapping;
import com.alex.unijourneybackend.infrastructure.web.error.ErrorLogger;
import com.alex.unijourneybackend.infrastructure.web.error.ProblemDetailFactory;
import com.alex.unijourneybackend.infrastructure.web.error.ProblemDetailResponseWriter;
import com.alex.unijourneybackend.infrastructure.web.filter.CorrelationIdFilter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** 401 per richieste non autenticate a URL protetti: ProblemDetail invece di redirect o pagina HTML. */
@Component
public class UniJourneyAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ProblemDetailFactory problems;
    private final ProblemDetailResponseWriter writer;
    private final ErrorLogger errorLogger;

    public UniJourneyAuthenticationEntryPoint(ProblemDetailFactory problems, ProblemDetailResponseWriter writer, ErrorLogger errorLogger) {
        this.problems = problems;
        this.writer = writer;
        this.errorLogger = errorLogger;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex) throws IOException {
        ErrorCode code = ErrorCode.AUTHENTICATION_REQUIRED;
        ProblemDetail problem = problems.create(code, code.title(), request.getRequestURI(), CorrelationIdFilter.currentTraceId(request));
        errorLogger.log(ex, ErrorHttpMapping.statusOf(code), code, request.getMethod(), request.getRequestURI());
        writer.write(response, problem);
    }


}
