package com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.service;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Which account an identity of Google or GitHub opens ({@code auth.federated_identities}). The provider's
 * identifier decides, because an address can change hands; the verified address only links an identity
 * never seen before. An account that already has another identity of the same provider is not linked again:
 * its holder signs in with the password, and an administrator can remove the old link (docs/runbooks/sign-in.md).
 */
@Component
public class FederatedIdentities {

    private final JdbcClient jdbc;

    public FederatedIdentities(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** The username of the account to open; empty if there is none, or the address is linked to another identity. */
    @Transactional
    public Optional<String> usernameOf(String provider, String subject, String verifiedEmail) {
        Optional<String> linked = linkedTo(provider, subject);
        if (linked.isPresent()) return linked;
        jdbc.sql("""
            INSERT INTO auth.federated_identities (provider, subject, user_id)
            SELECT :provider, :subject, id FROM auth.users WHERE lower(username) = lower(:email) AND NOT deleted
            ON CONFLICT DO NOTHING
            """)
            .param("provider", provider).param("subject", subject).param("email", verifiedEmail)
            .update();
        return linkedTo(provider, subject);
    }

    private Optional<String> linkedTo(String provider, String subject) {
        return jdbc.sql("""
            SELECT u.username FROM auth.federated_identities i JOIN auth.users u ON u.id = i.user_id
            WHERE i.provider = :provider AND i.subject = :subject AND NOT u.deleted
            """)
            .param("provider", provider).param("subject", subject)
            .query(String.class).optional();
    }
}
