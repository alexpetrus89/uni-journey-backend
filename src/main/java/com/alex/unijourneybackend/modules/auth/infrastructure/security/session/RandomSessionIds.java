package com.alex.unijourneybackend.modules.auth.infrastructure.security.session;

import org.springframework.session.SessionIdGenerator;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.application.token.OneTimeTokens;

/**
 * Session ids of 256 random bits instead of Spring Session's UUIDs, which have 122: OWASP ASVS 5.0.0 (7.2.3)
 * asks for at least 128, because who guesses an id is signed in.
 */
@Component
public class RandomSessionIds implements SessionIdGenerator {

    @Override
    public String generate() {
        return OneTimeTokens.newToken();
    }
}
