-- ============================================================
-- PROFESSOR INVITATIONS
-- Codici monouso emessi da un admin per la registrazione pubblica
-- dei professori. Si salva solo l'hash SHA-256 del codice.
-- ============================================================

CREATE TABLE people.professor_invitations
(
    id          uuid                        NOT NULL,
    code_hash   varchar(64)                 NOT NULL,
    email       varchar(50)                 NOT NULL,
    issued_by   varchar(50)                 NOT NULL,
    created_at  timestamp(6) with time zone NOT NULL,
    expires_at  timestamp(6) with time zone NOT NULL,
    used_at     timestamp(6) with time zone,
    version     bigint,

    CONSTRAINT pk_professor_invitations
        PRIMARY KEY (id),

    CONSTRAINT uq_professor_invitation_code_hash
        UNIQUE (code_hash),

    CONSTRAINT ck_professor_invitation_expiry
        CHECK (expires_at > created_at)
);

-- Inviti ancora utilizzabili per indirizzo (consultazione da parte degli admin)
CREATE INDEX ix_professor_invitations_open
    ON people.professor_invitations (email, expires_at)
    WHERE used_at IS NULL;
