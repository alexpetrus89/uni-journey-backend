-- ============================================================
-- V24: second factor of the administrators, no more periodic password expiry
--
-- auth.second_factors: one row per account that started to enroll. The TOTP secret must be
-- readable by the server (it computes the same codes as the phone), so it is encrypted by the
-- application with a key that lives in Vault only: a dump or a backup of this table is useless
-- alone. last_step is the last 30-second step accepted: a code works once (RFC 6238, 5.2).
--
-- auth.recovery_codes: one-time codes, stored as salted SHA-256.
--
-- Passwords: NIST SP 800-63B-4 (3.1.1.2) forbids periodic changes, which lead to predictable
-- passwords. The expiry dates already assigned are lifted; the column stays, to force a change
-- when a password is known to be compromised.
-- ============================================================

CREATE TABLE auth.second_factors (
    account_id        uuid                        NOT NULL,
    totp_secret       varchar(255),
    totp_enabled_at   timestamp(6) with time zone,
    last_step         bigint                      NOT NULL DEFAULT -1,
    pending_secret    varchar(255),
    failed_attempts   integer                     NOT NULL DEFAULT 0,
    locked_until      timestamp(6) with time zone,
    version           bigint                      NOT NULL DEFAULT 0,

    CONSTRAINT pk_second_factors PRIMARY KEY (account_id),
    CONSTRAINT fk_second_factors_account FOREIGN KEY (account_id) REFERENCES auth.users (id),
    CONSTRAINT ck_second_factors_totp CHECK ((totp_secret IS NULL) = (totp_enabled_at IS NULL)),
    CONSTRAINT ck_second_factors_failed_attempts CHECK (failed_attempts >= 0)
);

CREATE TABLE auth.recovery_codes (
    account_id uuid                        NOT NULL,
    position   integer                     NOT NULL,
    salt       varchar(32)                 NOT NULL,
    code_hash  varchar(64)                 NOT NULL,
    used_at    timestamp(6) with time zone,

    CONSTRAINT pk_recovery_codes PRIMARY KEY (account_id, position),
    CONSTRAINT fk_recovery_codes_second_factor FOREIGN KEY (account_id)
        REFERENCES auth.second_factors (account_id) ON DELETE CASCADE
);

UPDATE auth.credentials SET credentials_expiration_date = NULL WHERE credentials_expiration_date IS NOT NULL;
