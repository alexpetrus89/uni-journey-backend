-- ============================================================
-- V29: which account of Google or GitHub belongs to which account here
--
-- An e-mail address can pass from one person to another, the provider's own identifier of an account
-- ("sub", or GitHub's id) cannot (OpenID Connect Core, 5.7; OWASP ASVS 5.0.0, 10.5.2). The verified address
-- links the two at the first sign-in; from then on only the identifier counts.
-- ============================================================

CREATE TABLE auth.federated_identities (
    provider  varchar(20)                 NOT NULL,
    subject   varchar(255)                NOT NULL,
    user_id   uuid                        NOT NULL,
    linked_at timestamp(6) with time zone NOT NULL DEFAULT now(),

    CONSTRAINT pk_federated_identities PRIMARY KEY (provider, subject),
    CONSTRAINT uk_federated_identities_account UNIQUE (user_id, provider),
    CONSTRAINT fk_federated_identities_account FOREIGN KEY (user_id) REFERENCES auth.users (id)
);
