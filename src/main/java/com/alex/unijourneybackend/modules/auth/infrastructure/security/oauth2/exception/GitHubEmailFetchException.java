package com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.exception;

import java.io.Serial;

public class GitHubEmailFetchException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public GitHubEmailFetchException(String message) {
        super(message);
    }

    public GitHubEmailFetchException(String message, Throwable cause) {
        super(message, cause);
    }


}
