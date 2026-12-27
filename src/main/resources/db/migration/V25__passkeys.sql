-- ============================================================
-- V25: passkeys (WebAuthn credentials) as second factor of the administrators
--
-- Nothing here is secret: a passkey is a key pair whose private half never leaves the
-- authenticator (phone, Windows Hello, security key). attestation_object holds the public key and
-- the data the authenticator signed at registration, Base64url as received. signature_count is the
-- authenticator's counter: one that goes backwards betrays a cloned key.
--
-- credential_id is the primary key: WebAuthn wants it unique across the accounts.
-- ============================================================

CREATE TABLE auth.passkeys (
    credential_id      varchar(1400)               NOT NULL,
    account_id         uuid                        NOT NULL,
    label              varchar(60)                 NOT NULL,
    attestation_object text                        NOT NULL,
    transports         varchar(120)                NOT NULL,
    signature_count    bigint                      NOT NULL,
    synced             boolean                     NOT NULL,
    created_at         timestamp(6) with time zone NOT NULL,
    last_used_at       timestamp(6) with time zone,

    CONSTRAINT pk_passkeys PRIMARY KEY (credential_id),
    CONSTRAINT fk_passkeys_second_factor FOREIGN KEY (account_id)
        REFERENCES auth.second_factors (account_id) ON DELETE CASCADE,
    CONSTRAINT ck_passkeys_signature_count CHECK (signature_count >= 0)
);

CREATE INDEX ix_passkeys_account ON auth.passkeys (account_id);
