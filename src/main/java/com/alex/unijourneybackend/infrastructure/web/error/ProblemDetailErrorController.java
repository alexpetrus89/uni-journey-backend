package com.alex.unijourneybackend.infrastructure.web.error;

import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.common.domain.exception.UniJourneyException;
import com.alex.unijourneybackend.infrastructure.web.filter.CorrelationIdFilter;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Sostituisce il BasicErrorController di Spring Boot: anche gli errori che non passano dal
 * controller advice (sendError, eccezioni nei filtri, 404 del container) escono come ProblemDetail.
 * Il dettaglio e' sempre il titolo generico del codice: qui non si sa chi ha prodotto l'errore.
 */
@RestController
public class ProblemDetailErrorController implements ErrorController {

    private final ProblemDetailFactory problems;
    private final ErrorLogger errorLogger;

    public ProblemDetailErrorController(ProblemDetailFactory problems, ErrorLogger errorLogger) {
        this.problems = problems;
        this.errorLogger = errorLogger;
    }

    // Every method on purpose: the container forwards the failed request with its own method, and the
    // handler only describes the error, it changes nothing.
    // nosemgrep: java.spring.security.unrestricted-request-mapping.unrestricted-request-mapping
    @RequestMapping("${server.error.path:${error.path:/error}}")
    public ResponseEntity<ProblemDetail> error(HttpServletRequest request) {

        HttpStatusCode status = HttpStatusCode.valueOf(request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE) instanceof Integer code ? code : 500);
        Throwable exception = request.getAttribute(RequestDispatcher.ERROR_EXCEPTION) instanceof Throwable t ? t : null;

        ErrorCode code = exception instanceof UniJourneyException applicationException ? applicationException.getCode() : ErrorHttpMapping.codeOf(status);
        String path = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI) instanceof String uri ? uri : request.getRequestURI();

        ProblemDetail problem = problems.create(code, status, code.title(), path, CorrelationIdFilter.currentTraceId(request));
        errorLogger.log(exception, status, code, request.getMethod(), path);

        return ResponseEntity
            .status(status)
            .contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(problem);
    }


}
