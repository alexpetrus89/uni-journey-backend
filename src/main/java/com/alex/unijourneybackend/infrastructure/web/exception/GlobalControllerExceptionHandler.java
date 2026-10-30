package com.alex.unijourneybackend.infrastructure.web.exception;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpClientErrorException.Unauthorized;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.alex.unijourneybackend.common.domain.exception.BusinessException;
import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.common.domain.exception.DuplicateTaxCodeException;
import com.alex.unijourneybackend.common.domain.exception.DuplicateUsernameException;
import com.alex.unijourneybackend.common.domain.exception.InvalidDomainStateException;
import com.alex.unijourneybackend.common.domain.exception.PasswordAlreadyUsedException;
import com.alex.unijourneybackend.common.domain.exception.ResourceOwnershipException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.infrastructure.web.dto.ErrorResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;

/**
 * Global Exception Handling
 *
 * Un controller advice consente di utilizzare esattamente le stesse tecniche
 * di gestione delle eccezioni, ma di applicarle all'intera applicazione, non
 * solo a un singolo controller.
 * È possibile considerarle come un intercettore guidato dall'annotazione.
 *
 * Qualsiasi classe annotata con @ControllerAdvice diventa un controller-advice
 * e sono supportati tre tipi di metodo:
 *
 * 1) Metodi di gestione delle eccezioni annotati con @ExceptionHandler.
 * 2) Metodi di miglioramento del modello (per aggiungere dati aggiuntivi
 *    al modello) annotati con @ModelAttribute.
 *
 * Un controller advice consente di utilizzare esattamente le stesse tecniche
 * di gestione delle eccezioni, ma di applicarle all'intera applicazione, non
 * solo a un singolo controller.
 * È possibile considerarle come un intercettore guidato dall'annotazione.
 *
 * Qualsiasi classe annotata con @ControllerAdvice diventa un controller-advice
 * e sono supportati tre tipi di metodo:
 *
 * 1) Metodi di gestione delle eccezioni annotati con @ExceptionHandler.
 *
 * 2) Metodi di miglioramento del modello (per aggiungere dati aggiuntivi
 *    al modello) annotati con @ModelAttribute.
 *
 * Nota che questi attributi non sono disponibili per le viste di gestione
 * delle eccezioni.
 *
 * 3) Metodi di inizializzazione del binder (utilizzati per configurare la
 *    gestione dei form) annotati con @InitBinder.
 *
 * Ci occuperemo solo della gestione delle eccezioni: per maggiori informazioni
 * sui metodi @ControllerAdvice, consultate il manuale online.
 *
 *
 * Tutti i gestori di eccezioni che hai visto sopra possono essere definiti su
 * una classe controller-advice, ma ora si applicano alle eccezioni generate da
 * qualsiasi controller. Ecco un semplice esempio:
 */


@RestControllerAdvice
public class GlobalControllerExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalControllerExceptionHandler.class);
    public static final String VALIDATION_FAILED = "Validation failed";


    // =========================
    // 400 — Bad Request
    // =========================
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage(), req, Map.of());
    }


    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        LinkedHashMap<String, String> errors = new LinkedHashMap<>();

        ex.getBindingResult().getFieldErrors().forEach(fe ->
            errors.putIfAbsent(normalizeField(fe.getField()),
                fe.getDefaultMessage() != null ? fe.getDefaultMessage() : "Invalid value")
        );

        ex.getBindingResult().getGlobalErrors().forEach(oe ->
            errors.putIfAbsent("request",
                oe.getDefaultMessage() != null ? oe.getDefaultMessage() : VALIDATION_FAILED)
        );

        String message = errors.values().stream().findFirst().orElse(VALIDATION_FAILED);

        return build(HttpStatus.BAD_REQUEST, message, req, errors);
    }


    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex, HttpServletRequest req) {
        LinkedHashMap<String, String> errors = new LinkedHashMap<>();

        ex.getConstraintViolations().forEach(cv -> {
            String path  = cv.getPropertyPath().toString();
            String field = path.contains(".") ? path.substring(path.lastIndexOf('.') + 1) : path;
            errors.putIfAbsent(field, cv.getMessage());
        });

        String message = errors.values().stream().findFirst().orElse(VALIDATION_FAILED);

        return build(HttpStatus.BAD_REQUEST, message, req, errors);
    }


    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(BusinessException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Malformed request body", req, Map.of());
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParam(MissingServletRequestParameterException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Missing parameter: " + ex.getParameterName(), req, Map.of());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Invalid value for parameter '" + ex.getName() + "'", req, Map.of());
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleMethodValidation(HandlerMethodValidationException ex, HttpServletRequest req) {
        String message = ex.getAllErrors()
            .stream()
            .map(error -> error == null ? null : error.getDefaultMessage())
            .filter(Objects::nonNull)
            .findFirst()
            .orElse(VALIDATION_FAILED);
        return build(HttpStatus.BAD_REQUEST, message, req, Map.of());
    }



    // =========================
    // 401 — Unauthorized
    // =========================
    @ExceptionHandler(Unauthorized.class)
    public ResponseEntity<ErrorResponse> handleUnauthorized(Unauthorized ex, HttpServletRequest req) {
        return build(HttpStatus.UNAUTHORIZED, ex.getMessage(), req, Map.of());
    }


    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException ex, HttpServletRequest req) {
        return build(HttpStatus.UNAUTHORIZED, "Authentication required", req, Map.of());
    }




    // =========================
    // 403 — Forbidden
    // =========================
    @ExceptionHandler(LockedException.class)
    public ResponseEntity<ErrorResponse> handleLocked(LockedException ex, HttpServletRequest req) {
        return build(HttpStatus.FORBIDDEN, "Account locked", req, Map.of());
    }


    /**
     * IMPORTANTE: questo handler deve restare in questa classe (non basta
     * affidarsi al comportamento di default di Spring Security) perché il
     * catch-all @ExceptionHandler(Exception.class) qui sotto intercetta
     * AccessDeniedException PRIMA che possa raggiungere
     * ExceptionTranslationFilter — altrimenti verrebbe mappata (erroneamente)
     * a 500 invece che 403.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex, HttpServletRequest req) {
        return build(HttpStatus.FORBIDDEN, ex.getMessage(), req, Map.of());
    }


    /**
     * IMPORTANTE: questo handler deve restare in questa classe (non basta
     * affidarsi al comportamento di default di Spring Security) perché il
     * catch-all @ExceptionHandler(Exception.class) qui sotto intercetta
     * AccessDeniedException PRIMA che possa raggiungere
     * ExceptionTranslationFilter — altrimenti verrebbe mappata (erroneamente)
     * a 500 invece che 403.
     */
    @ExceptionHandler(ResourceOwnershipException.class)
    public ResponseEntity<ErrorResponse> handleOwnership(ResourceOwnershipException ex, HttpServletRequest req) {
        return build(HttpStatus.FORBIDDEN, "Access denied", req, Map.of());
    }


    // =========================
    // 404 — Not Found
    // =========================
    @ExceptionHandler(UsernameNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleUserNotFound(UsernameNotFoundException ex, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(NoSuchElementException ex, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, "Resource not found", req, Map.of());
    }





    // =========================
    // 409 — Conflict
    // =========================
    @ExceptionHandler(DuplicateUsernameException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateUsername(DuplicateUsernameException ex, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(DuplicateTaxCodeException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateTaxCode(DuplicateTaxCodeException ex, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(PasswordAlreadyUsedException.class)
    public ResponseEntity<ErrorResponse> handlePasswordReused(PasswordAlreadyUsedException ex, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(StateConflictException.class)
    public ResponseEntity<ErrorResponse> handleStateConflict(StateConflictException ex, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), req, Map.of());
    }



    // =========================
    // 500 — Fallback generico
    // =========================
    @ExceptionHandler(InvalidDomainStateException.class)
    public ResponseEntity<ErrorResponse> handleInvalidDomain(InvalidDomainStateException ex, HttpServletRequest req) {
        log.error("Invalid persisted state: {}", ex.getMessage(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred", req, Map.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Exception ex, HttpServletRequest req) {
        // Mai esporre ex.getMessage() in produzione
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred", req, Map.of());
    }


    // =========================
    // 503 — Service Unavailable
    // =========================
    @ExceptionHandler(DataAccessServiceException.class)
    public ResponseEntity<ErrorResponse> handleDataAccess(DataAccessServiceException ex, HttpServletRequest req) {
        // Non esporre dettagli interni del DB al client
        return build(HttpStatus.SERVICE_UNAVAILABLE, "Database error, please try again later", req, Map.of());
    }


    // =========================
    // Builder
    // =========================
    private ResponseEntity<ErrorResponse> build(
        HttpStatus status,
        String message,
        HttpServletRequest req,
        Map<String, String> errors
    ) {
        return ResponseEntity
            .status(status.value())
            .body(new ErrorResponse(
                status.value(),
                status.getReasonPhrase(),
                message,
                req.getRequestURI(),
                Instant.now(),
                errors
            ));
    }


    private String normalizeField(String fieldName) {
        if (fieldName == null || fieldName.isBlank()) return "request";
        return fieldName.contains(".") ? fieldName.substring(0, fieldName.indexOf('.')) : fieldName;
    }


}





