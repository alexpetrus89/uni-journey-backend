package com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.exception;

public class GitHubEmailFetchException extends RuntimeException {

    public GitHubEmailFetchException(String message) {
        super(message);
    }

    public GitHubEmailFetchException(String message, Throwable cause) {
        super(message, cause);
    }


}
