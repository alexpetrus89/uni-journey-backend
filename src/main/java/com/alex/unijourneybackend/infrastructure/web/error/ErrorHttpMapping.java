package com.alex.unijourneybackend.infrastructure.web.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;

/** Unico punto in cui le categorie di dominio diventano status HTTP, e viceversa. */
public final class ErrorHttpMapping {

    private ErrorHttpMapping() {}

    public static HttpStatus statusOf(ErrorCode code) {
        return switch (code.category()) {
            case VALIDATION      -> HttpStatus.BAD_REQUEST;
            case BUSINESS_RULE   -> HttpStatus.UNPROCESSABLE_CONTENT;
            case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
            case FORBIDDEN       -> HttpStatus.FORBIDDEN;
            case NOT_FOUND       -> HttpStatus.NOT_FOUND;
            case CONFLICT        -> HttpStatus.CONFLICT;
            case RATE_LIMITED    -> HttpStatus.TOO_MANY_REQUESTS;
            case PROTOCOL        -> protocolStatus(code);
            case UPSTREAM        -> HttpStatus.BAD_GATEWAY;
            case UNAVAILABLE     -> HttpStatus.SERVICE_UNAVAILABLE;
            case INTERNAL        -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    /** Codice di default per uno status prodotto dal framework (eccezioni di Spring MVC, /error). */
    public static ErrorCode codeOf(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> ErrorCode.MALFORMED_REQUEST;
            case 401 -> ErrorCode.AUTHENTICATION_REQUIRED;
            case 403 -> ErrorCode.ACCESS_DENIED;
            case 404 -> ErrorCode.RESOURCE_NOT_FOUND;
            case 405 -> ErrorCode.METHOD_NOT_ALLOWED;
            case 406 -> ErrorCode.NOT_ACCEPTABLE;
            case 409 -> ErrorCode.STATE_CONFLICT;
            case 413 -> ErrorCode.PAYLOAD_TOO_LARGE;
            case 415 -> ErrorCode.UNSUPPORTED_MEDIA_TYPE;
            case 422 -> ErrorCode.BUSINESS_RULE_VIOLATION;
            case 429 -> ErrorCode.TOO_MANY_REQUESTS;
            case 502, 504 -> ErrorCode.UPSTREAM_ERROR;
            case 503 -> ErrorCode.SERVICE_UNAVAILABLE;
            default  -> status.is5xxServerError() ? ErrorCode.INTERNAL_ERROR : ErrorCode.REQUEST_REJECTED;
        };
    }

    private static HttpStatus protocolStatus(ErrorCode code) {
        return switch (code) {
            case METHOD_NOT_ALLOWED     -> HttpStatus.METHOD_NOT_ALLOWED;
            case NOT_ACCEPTABLE         -> HttpStatus.NOT_ACCEPTABLE;
            case UNSUPPORTED_MEDIA_TYPE -> HttpStatus.UNSUPPORTED_MEDIA_TYPE;
            case PAYLOAD_TOO_LARGE      -> HttpStatus.CONTENT_TOO_LARGE;
            default                     -> HttpStatus.BAD_REQUEST;
        };
    }

    public static boolean exposesDetail(ErrorCode code) {
        return code.category().exposeDetail();
    }


}
