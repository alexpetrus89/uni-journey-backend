package com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.exception;

import java.io.Serial;

import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;

/**
 * The verified primary e-mail of a GitHub account could not be read. An authentication failure,
 * not a server error: the OAuth2 login filter sends the user back to sign-in instead of a 500.
 */
public class GitHubEmailFetchException extends OAuth2AuthenticationException {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final String ERROR_CODE = "github_email_unavailable";

    public GitHubEmailFetchException(String message) {
        super(new OAuth2Error(ERROR_CODE), message);
    }

    public GitHubEmailFetchException(String message, Throwable cause) {
        super(new OAuth2Error(ERROR_CODE), message, cause);
    }
}
