package com.alex.unijourneybackend.common.domain.exception;

/**
 * Codici d'errore stabili, parte del contratto pubblico dell'API: il frontend decide in base al
 * {@code code}, mai sul testo del messaggio. Un codice non va rinominato ne' riusato con un
 * significato diverso; se ne aggiunge uno nuovo.
 */
public enum ErrorCode {

    // 400
    VALIDATION_FAILED(ErrorCategory.VALIDATION, "Validation failed"),
    MALFORMED_REQUEST(ErrorCategory.VALIDATION, "Malformed request"),
    DOMAIN_VALIDATION(ErrorCategory.VALIDATION, "Invalid data"),
    INVALID_REQUEST(ErrorCategory.VALIDATION, "Invalid request"),
    INVALID_INVITATION(ErrorCategory.VALIDATION, "Invalid or expired invitation code"),
    /** A file of a kind, size, name or number a request does not accept. */
    ATTACHMENT_REJECTED(ErrorCategory.VALIDATION, "Attachment not accepted"),
    /** Enrolling in a master's degree course without a bachelor's degree, of this university or declared. */
    EXTERNAL_DEGREE_REQUIRED(ErrorCategory.VALIDATION, "Bachelor's degree required"),

    // 422
    BUSINESS_RULE_VIOLATION(ErrorCategory.BUSINESS_RULE, "Business rule violated"),
    /** The prerequisite would close a cycle, or is taught after the course. */
    PREREQUISITE_NOT_ALLOWED(ErrorCategory.BUSINESS_RULE, "Prerequisite not allowed"),
    /** Publishing a curriculum that does not respect every rule. */
    CURRICULUM_NOT_READY(ErrorCategory.BUSINESS_RULE, "Curriculum not ready"),
    MANDATORY_COURSE(ErrorCategory.BUSINESS_RULE, "Mandatory course cannot be replaced"),

    // 401 / 403
    AUTHENTICATION_REQUIRED(ErrorCategory.UNAUTHENTICATED, "Authentication required"),
    INVALID_CREDENTIALS(ErrorCategory.UNAUTHENTICATED, "Invalid username or password"),
    /** Right password, but older than the validity period: it must be changed (e.g. with a reset). */
    PASSWORD_EXPIRED(ErrorCategory.UNAUTHENTICATED, "Password expired"),
    ACCOUNT_LOCKED(ErrorCategory.FORBIDDEN, "Account locked"),
    ACCESS_DENIED(ErrorCategory.FORBIDDEN, "Access denied"),
    /** Changing the password: the current one, asked again, is not right. */
    CURRENT_PASSWORD_INVALID(ErrorCategory.FORBIDDEN, "Wrong current password"),
    CSRF_TOKEN_INVALID(ErrorCategory.FORBIDDEN, "Invalid or missing CSRF token"),
    SELF_REGISTRATION_NOT_ALLOWED(ErrorCategory.FORBIDDEN, "Public registration is not allowed for this role"),
    ROLE_NOT_GRANTED(ErrorCategory.FORBIDDEN, "This account does not have the requested role"),
    SELF_ACTION_FORBIDDEN(ErrorCategory.FORBIDDEN, "Administrators cannot change their own account"),
    /** Restart/shutdown of the server: the PIN given is not the configured one. */
    SYSTEM_PIN_INVALID(ErrorCategory.FORBIDDEN, "Wrong system PIN"),
    /** The super admin cannot be removed, nor his permissions changed: he has them all. */
    SUPER_ADMIN_PROTECTED(ErrorCategory.FORBIDDEN, "The super admin cannot be changed this way"),
    /** The ADMIN role needs a second factor this session has not proved (or not recently enough). */
    SECOND_FACTOR_REQUIRED(ErrorCategory.FORBIDDEN, "Second factor required"),
    /** Proved, but too long ago for this action: prove it again and repeat the request. */
    SECOND_FACTOR_STEP_UP(ErrorCategory.FORBIDDEN, "Recent second factor required"),
    /** The ADMIN role needs a second factor and the account has none yet: it must enroll one. */
    SECOND_FACTOR_SETUP_REQUIRED(ErrorCategory.FORBIDDEN, "Second factor not set up"),
    SECOND_FACTOR_INVALID(ErrorCategory.FORBIDDEN, "Wrong or already used code"),

    // 404
    RESOURCE_NOT_FOUND(ErrorCategory.NOT_FOUND, "Resource not found"),

    // 409
    USERNAME_TAKEN(ErrorCategory.CONFLICT, "Username already taken"),
    TAX_CODE_TAKEN(ErrorCategory.CONFLICT, "Tax code already registered"),
    PASSWORD_REUSED(ErrorCategory.CONFLICT, "Password already used"),
    /** The only second factor left cannot be removed: only a reset leaves an administrator without. */
    SECOND_FACTOR_LAST(ErrorCategory.CONFLICT, "Last second factor"),
    SECOND_FACTOR_TOO_MANY_PASSKEYS(ErrorCategory.CONFLICT, "Too many passkeys"),
    STATE_CONFLICT(ErrorCategory.CONFLICT, "Operation not allowed in the current state"),
    CONCURRENT_MODIFICATION(ErrorCategory.CONFLICT, "The resource was modified by another request"),
    PROFILE_EXISTS(ErrorCategory.CONFLICT, "The account already has this profile"),
    LAST_PROFILE(ErrorCategory.CONFLICT, "The last profile of an account cannot be removed"),
    /** Booking an exam whose lectures are not over yet in the student's plan. */
    EXAM_NOT_OPEN(ErrorCategory.CONFLICT, "Exam not open to this student yet"),
    /** Booking an exam before passing its prerequisites. */
    PREREQUISITES_MISSING(ErrorCategory.CONFLICT, "Prerequisites not passed yet"),
    /** Booking an exam, or awarding a degree, before the administration has verified the degree declared at the enrollment. */
    EXTERNAL_DEGREE_NOT_VERIFIED(ErrorCategory.CONFLICT, "Declared degree not verified yet"),
    CURRICULUM_NAME_TAKEN(ErrorCategory.CONFLICT, "Curriculum name already used"),
    /** A degree course that has curricula must keep offering one. */
    LAST_CURRICULUM(ErrorCategory.CONFLICT, "The last curriculum offered cannot be withdrawn"),
    CONFLICT_OF_INTEREST(ErrorCategory.CONFLICT, "Conflict of interest"),
    ACCOUNT_EXISTS(ErrorCategory.CONFLICT, "Account already exists"),


    // protocollo HTTP (status preso dall'eccezione di Spring)
    METHOD_NOT_ALLOWED(ErrorCategory.PROTOCOL, "Method not allowed"),
    NOT_ACCEPTABLE(ErrorCategory.PROTOCOL, "Not acceptable"),
    UNSUPPORTED_MEDIA_TYPE(ErrorCategory.PROTOCOL, "Unsupported media type"),
    PAYLOAD_TOO_LARGE(ErrorCategory.PROTOCOL, "Payload too large"),
    REQUEST_REJECTED(ErrorCategory.PROTOCOL, "Request rejected"),

    // 429
    TOO_MANY_REQUESTS(ErrorCategory.RATE_LIMITED, "Too many requests"),
    /** Too many wrong system PINs from this account: restart/shutdown refused for a while. */
    SYSTEM_PIN_LOCKED(ErrorCategory.RATE_LIMITED, "Too many wrong system PINs"),
    /** Too many wrong second-factor codes: refused for a while, the right one included. */
    SECOND_FACTOR_LOCKED(ErrorCategory.RATE_LIMITED, "Too many wrong codes"),

    // 5xx
    UPSTREAM_ERROR(ErrorCategory.UPSTREAM, "External service error"),
    SERVICE_UNAVAILABLE(ErrorCategory.UNAVAILABLE, "Service temporarily unavailable"),
    /** No system PIN configured (SYSTEM_CONTROL_PIN in Vault): restart/shutdown are off. */
    SYSTEM_PIN_NOT_CONFIGURED(ErrorCategory.UNAVAILABLE, "System PIN not configured"),
    /** No key to encrypt the TOTP secrets (MFA_ENCRYPTION_KEY in Vault). */
    SECOND_FACTOR_NOT_CONFIGURED(ErrorCategory.UNAVAILABLE, "Second factor not configured"),
    INTERNAL_ERROR(ErrorCategory.INTERNAL, "An unexpected error occurred"),
    CORRUPTED_STATE(ErrorCategory.INTERNAL, "An unexpected error occurred");

    private final ErrorCategory category;
    private final String title;

    ErrorCode(ErrorCategory category, String title) {
        this.category = category;
        this.title = title;
    }

    public ErrorCategory category() {
        return category;
    }

    /** Descrizione breve e fissa del tipo di errore (il {@code title} del ProblemDetail). */
    public String title() {
        return title;
    }

    /** Identificativo leggibile nell'URI del tipo, es. {@code username-taken}. */
    public String slug() {
        return name().toLowerCase().replace('_', '-');
    }


}
