package com.alex.unijourneybackend.infrastructure.web.error;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;

import org.apache.tomcat.util.http.InvalidParameterException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.RecoverableDataAccessException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.firewall.RequestRejectedException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.util.DisconnectedClientHelper;
import org.springframework.web.multipart.MultipartException;

import com.alex.unijourneybackend.common.domain.exception.ConcurrentUpdateException;
import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.ErrorCategory;
import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.common.domain.exception.UniJourneyException;
import com.alex.unijourneybackend.infrastructure.web.filter.CorrelationIdFilter;

import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;

/**
 * Traduzione centralizzata delle eccezioni in ProblemDetail (RFC 9457).
 *
 * <p>Estende {@link ResponseEntityExceptionHandler}, che copre le eccezioni standard di Spring MVC
 * (405, 406, 415, 413, parametri mancanti, body illeggibile, {@code ResponseStatusException}...)
 * con lo status corretto. Ogni risposta passa da {@link #handleExceptionInternal}, che aggiunge
 * {@code code}, {@code traceId}, {@code timestamp} e applica la politica di log.
 *
 * <p>Le eccezioni applicative non hanno handler dedicati: estendono {@link UniJourneyException}
 * e portano con se' il proprio {@link ErrorCode}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String NO_VALUE_PRESENT = "No value present";
    private static final String RETRY_AFTER_SECONDS = "5";
    /** Chiave usata per gli errori che non riguardano un singolo campo del payload. */
    private static final String GLOBAL_ERROR_FIELD = "request";
    private static final AuthenticationTrustResolver TRUST_RESOLVER = new AuthenticationTrustResolverImpl();

    private final ProblemDetailFactory problems;
    private final ErrorLogger errorLogger;

    public GlobalExceptionHandler(ProblemDetailFactory problems, ErrorLogger errorLogger) {
        this.problems = problems;
        this.errorLogger = errorLogger;
    }


    // =========================
    // Eccezioni applicative
    // =========================
    @ExceptionHandler(UniJourneyException.class)
    public ResponseEntity<Object> handleApplication(UniJourneyException ex, WebRequest request) {
        ErrorCode code = ex.getCode();
        boolean expose = ErrorHttpMapping.exposesDetail(code);

        ProblemDetail problem = create(code, expose ? ex.getMessage() : code.title(), request);
        if (expose)
            ProblemDetailFactory.addFieldErrors(problem, ex.getFieldErrors());

        return handleExceptionInternal(ex, problem, new HttpHeaders(), ErrorHttpMapping.statusOf(code), request);
    }


    // =========================
    // 400
    // =========================
    /** Invarianti di dominio: il messaggio e' scritto per l'utente. */
    @ExceptionHandler(DomainValidationException.class)
    public ResponseEntity<Object> handleDomainValidation(DomainValidationException ex, WebRequest request) {
        return respond(ex, ErrorCode.DOMAIN_VALIDATION, ex.getMessage(), request);
    }

    /**
     * Una IllegalArgumentException qualsiasi puo' venire da una libreria o da un bug: si risponde
     * 400 senza esporne il messaggio, che finisce solo nel log (WARN).
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Object> handleIllegalArgument(IllegalArgumentException ex, WebRequest request) {
        return respond(ex, ErrorCode.INVALID_REQUEST, ErrorCode.INVALID_REQUEST.title(), request);
    }

    /**
     * A query string or form that cannot be read: broken percent-encoding (Tomcat) or a character the
     * request firewall refuses. Both surface when a parameter is first read, inside the controller
     * call: the caller's mistake, so 400 and not the catch-all's 500.
     */
    @ExceptionHandler({ InvalidParameterException.class, RequestRejectedException.class })
    public ResponseEntity<Object> handleUnreadableParameters(RuntimeException ex, WebRequest request) {
        return respond(ex, ErrorCode.MALFORMED_REQUEST, ErrorCode.MALFORMED_REQUEST.title(), request);
    }

    /** An upload cut short or badly written. One that is too large is a 413 of the superclass. */
    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<Object> handleUnreadableUpload(MultipartException ex, WebRequest request) {
        return respond(ex, ErrorCode.MALFORMED_REQUEST, ErrorCode.MALFORMED_REQUEST.title(), request);
    }

    /** Validazione fuori dal binding MVC, es. {@code ValidatingCommandBus}. */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException ex, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations())
            errors.putIfAbsent(fieldOf(violation.getPropertyPath()), violation.getMessage());

        ProblemDetail problem = create(ErrorCode.VALIDATION_FAILED, firstOrTitle(errors, ErrorCode.VALIDATION_FAILED), request);
        ProblemDetailFactory.addFieldErrors(problem, errors);
        return handleExceptionInternal(ex, problem, new HttpHeaders(), ErrorHttpMapping.statusOf(ErrorCode.VALIDATION_FAILED), request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
        MethodArgumentNotValidException ex,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request
    ) {
        Map<String, String> errors = fieldErrors(ex.getBindingResult());
        ProblemDetail problem = problems.create(ErrorCode.VALIDATION_FAILED, status,
            firstOrTitle(errors, ErrorCode.VALIDATION_FAILED), path(request), traceId(request));
        ProblemDetailFactory.addFieldErrors(problem, errors);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    /** Validazione di parametri di metodo ({@code @Valid} su @RequestParam, @PathVariable...). */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
        HandlerMethodValidationException ex,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request
    ) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(result -> {
            String parameter = result.getMethodParameter().getParameterName();
            for (MessageSourceResolvable error : result.getResolvableErrors()) {
                String field = error instanceof FieldError fieldError ? normalizeField(fieldError.getField()) : parameter;
                errors.putIfAbsent(field != null ? field : GLOBAL_ERROR_FIELD, messageOf(error));
            }
        });

        ProblemDetail problem = problems.create(ErrorCode.VALIDATION_FAILED, status,
            firstOrTitle(errors, ErrorCode.VALIDATION_FAILED), path(request), traceId(request));
        ProblemDetailFactory.addFieldErrors(problem, errors);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }


    // =========================
    // 401 / 403 (eccezioni lanciate dentro un controller o un service)
    // =========================
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Object> handleAuthentication(AuthenticationException ex, WebRequest request) {
        ErrorCode code = ex instanceof LockedException ? ErrorCode.ACCOUNT_LOCKED : ErrorCode.AUTHENTICATION_REQUIRED;
        return respond(ex, code, code.title(), request);
    }

    /**
     * Senza questo handler il catch-all piu' sotto trasformerebbe in 500 anche gli
     * AccessDeniedException di {@code @PreAuthorize} (incluso AuthorizationDeniedException).
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Object> handleAccessDenied(AccessDeniedException ex, WebRequest request) {
        // Stessa regola di ExceptionTranslationFilter: utente anonimo -> 401, autenticato -> 403
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        ErrorCode code = authentication == null || TRUST_RESOLVER.isAnonymous(authentication)
            ? ErrorCode.AUTHENTICATION_REQUIRED
            : ErrorCode.ACCESS_DENIED;
        return respond(ex, code, code.title(), request);
    }


    // =========================
    // 404
    // =========================
    /**
     * Convenzione del progetto: {@code orElseThrow(() -> new NoSuchElementException("X not found"))}.
     * Il messaggio "No value present" di un {@code Optional.get()} nudo non dice nulla al client.
     */
    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Object> handleNotFound(NoSuchElementException ex, WebRequest request) {
        String message = ex.getMessage();
        String detail = message == null || message.isBlank() || NO_VALUE_PRESENT.equals(message)
            ? ErrorCode.RESOURCE_NOT_FOUND.title()
            : message;
        return respond(ex, ErrorCode.RESOURCE_NOT_FOUND, detail, request);
    }


    /**
     * Version conflict raised outside an adapter (e.g. flush at transaction commit).
     * Inside adapters DataAccessGuard already turns it into ConcurrentUpdateException.
     */
    @ExceptionHandler({ OptimisticLockingFailureException.class, OptimisticLockException.class })
    public ResponseEntity<Object> handleOptimisticLock(Exception ex, WebRequest request) {
        return respond(ex, ErrorCode.CONCURRENT_MODIFICATION, ConcurrentUpdateException.DEFAULT_MESSAGE, request);
    }


    // =========================
    // 503 — database o Redis non raggiungibili fuori da un adapter
    // =========================
    /**
     * Inside the adapters {@code DataAccessGuard} already turns these into
     * {@code DataAccessServiceException}. They get here when they happen outside one: the
     * connection is refused when the transaction starts ({@link CannotCreateTransactionException}),
     * a JdbcTemplate query in a service, Redis behind Spring Session. Transient, so 503 and not 500.
     */
    @ExceptionHandler({
        CannotCreateTransactionException.class,
        DataAccessResourceFailureException.class,
        TransientDataAccessException.class,
        RecoverableDataAccessException.class
    })
    public ResponseEntity<Object> handleUnavailable(Exception ex, WebRequest request) {
        return respond(ex, ErrorCode.SERVICE_UNAVAILABLE, ErrorCode.SERVICE_UNAVAILABLE.title(), request);
    }


    // =========================
    // 502 — chiamate in uscita
    // =========================
    /** Un errore (anche 401) ricevuto da un servizio esterno non e' un errore del nostro client. */
    @ExceptionHandler(RestClientException.class)
    public ResponseEntity<Object> handleUpstream(RestClientException ex, WebRequest request) {
        return respond(ex, ErrorCode.UPSTREAM_ERROR, ErrorCode.UPSTREAM_ERROR.title(), request);
    }


    // =========================
    // Client gone while the response was being written
    // =========================
    /**
     * A page left or reloaded before its data arrived closes the connection: nobody is there to
     * read an answer and nothing is broken, so no 500 in the log. Any other failure to write the
     * body (e.g. a type Jackson cannot serialize) is ours and stays an error.
     */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotWritable(
        HttpMessageNotWritableException ex,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request
    ) {
        if (DisconnectedClientHelper.isClientDisconnectedException(ex)) {
            logger.debug("Client disconnected: " + method(request) + " " + path(request));
            return null;
        }
        return super.handleHttpMessageNotWritable(ex, headers, status, request);
    }


    // =========================
    // 500 — fallback
    // =========================
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        return respond(ex, ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.title(), request);
    }


    // =========================
    // Punto di passaggio unico
    // =========================
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
        Exception ex,
        Object body,
        HttpHeaders headers,
        HttpStatusCode statusCode,
        WebRequest request
    ) {
        ProblemDetail problem;
        if (body instanceof ProblemDetail existing)
            problem = existing;
        else if (ex instanceof ErrorResponse errorResponse)
            // eccezioni standard di Spring MVC: si tiene il loro detail (es. "Method 'DELETE' is not supported.")
            problem = errorResponse.updateAndGetBody(getMessageSource(), LocaleContextHolder.getLocale());
        else
            problem = ProblemDetail.forStatus(statusCode);

        ErrorCode code = codeOf(problem, statusCode);
        problems.complete(problem, code, path(request), traceId(request));
        errorLogger.log(ex, statusCode, code, method(request), path(request));

        // every 503 says when to come back (the frontend repeats a GET once after this delay)
        HttpHeaders responseHeaders = new HttpHeaders();
        responseHeaders.putAll(headers);
        if (code.category() == ErrorCategory.UNAVAILABLE && !responseHeaders.containsHeader(HttpHeaders.RETRY_AFTER))
            responseHeaders.set(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS);

        return super.handleExceptionInternal(ex, problem, responseHeaders, statusCode, request);
    }


    // =========================
    // Helper
    // =========================
    private ResponseEntity<Object> respond(Exception ex, ErrorCode code, String detail, WebRequest request) {
        return handleExceptionInternal(ex, create(code, detail, request), new HttpHeaders(), ErrorHttpMapping.statusOf(code), request);
    }

    private ProblemDetail create(ErrorCode code, String detail, WebRequest request) {
        return problems.create(code, detail, path(request), traceId(request));
    }

    private static ErrorCode codeOf(ProblemDetail problem, HttpStatusCode status) {
        Map<String, Object> properties = problem.getProperties();
        if (properties != null && properties.get(ProblemDetailFactory.CODE) instanceof String code)
            return ErrorCode.valueOf(code);
        return ErrorHttpMapping.codeOf(status);
    }

    private static Map<String, String> fieldErrors(BindingResult bindingResult) {
        Map<String, String> errors = new LinkedHashMap<>();
        bindingResult.getFieldErrors().forEach(error ->
            errors.putIfAbsent(normalizeField(error.getField()), messageOf(error)));
        bindingResult.getGlobalErrors().forEach(error ->
            errors.putIfAbsent(GLOBAL_ERROR_FIELD, messageOf(error)));
        return errors;
    }

    /** {@code username.usernameAlreadyTaken} (nodo aggiunto da un validator) -> {@code username}. */
    private static String normalizeField(String field) {
        if (field == null || field.isBlank())
            return GLOBAL_ERROR_FIELD;
        int dot = field.indexOf('.');
        return dot > 0 ? field.substring(0, dot) : field;
    }

    /**
     * Ultimo nodo di tipo PROPERTY: salta i nodi METHOD/PARAMETER della validazione di metodo e
     * i record annidati (es. {@code registration.username} di RegisterInvitedProfessorCommand
     * diventa {@code username}, il nome del campo nel payload).
     */
    private static String fieldOf(Path path) {
        String field = null;
        for (Path.Node node : path)
            if (node.getKind() == jakarta.validation.ElementKind.PROPERTY && node.getName() != null)
                field = node.getName();
        return field != null ? field : GLOBAL_ERROR_FIELD;
    }

    private static String messageOf(MessageSourceResolvable error) {
        String message = error.getDefaultMessage();
        return message != null ? message : "Invalid value";
    }

    private static String firstOrTitle(Map<String, String> errors, ErrorCode code) {
        return errors.values().stream().findFirst().orElse(code.title());
    }

    private static HttpServletRequest servletRequest(WebRequest request) {
        return request instanceof NativeWebRequest nativeRequest
            ? nativeRequest.getNativeRequest(HttpServletRequest.class)
            : null;
    }

    private static String path(WebRequest request) {
        HttpServletRequest servlet = servletRequest(request);
        return servlet != null ? servlet.getRequestURI() : null;
    }

    private static String method(WebRequest request) {
        HttpServletRequest servlet = servletRequest(request);
        return servlet != null ? servlet.getMethod() : "-";
    }

    private static String traceId(WebRequest request) {
        return CorrelationIdFilter.currentTraceId(servletRequest(request));
    }


}
