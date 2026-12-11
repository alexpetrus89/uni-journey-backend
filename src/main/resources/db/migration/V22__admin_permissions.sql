-- ============================================================
-- V22: super admin and per-admin permissions
--
-- One administrator is the super admin: every admin panel, plus what only he may do (manage the
-- other admins and their permissions, the Vault UI). Every other admin reaches only the panels
-- granted to him (people.admin_permissions, one row per panel). Checked on every request.
-- ============================================================

ALTER TABLE people.admins ADD COLUMN super_admin boolean NOT NULL DEFAULT false;

-- at most one live super admin
CREATE UNIQUE INDEX uq_admins_single_super_admin ON people.admins (super_admin)
    WHERE super_admin AND NOT deleted;

CREATE TABLE people.admin_permissions (
    admin_id   uuid        NOT NULL,
    permission varchar(40) NOT NULL,
    CONSTRAINT admin_permissions_pkey PRIMARY KEY (admin_id, permission),
    CONSTRAINT fk_admin_permissions_admin FOREIGN KEY (admin_id) REFERENCES people.admins(id),
    CONSTRAINT ck_admin_permissions_permission CHECK (permission IN (
        'STUDENTS', 'PROFESSORS', 'ACCOUNT_CREATION', 'ACCOUNTS', 'BLOCKED_IPS',
        'AUDIT_LOG', 'MONITORING', 'MESSAGE_BROKER', 'SERVER'))
);

-- An existing installation: its first administrator (oldest account) becomes the super admin, and
-- any other administrator keeps every panel he had until now (the super admin narrows them later).
UPDATE people.admins SET super_admin = true
WHERE id = (
    SELECT a.id FROM people.admins a JOIN auth.users u ON u.id = a.id
    WHERE NOT a.deleted
    ORDER BY u.created_at, a.id
    LIMIT 1);

INSERT INTO people.admin_permissions (admin_id, permission)
SELECT a.id, p.permission
FROM people.admins a
CROSS JOIN (VALUES ('STUDENTS'), ('PROFESSORS'), ('ACCOUNT_CREATION'), ('ACCOUNTS'), ('BLOCKED_IPS'),
                   ('AUDIT_LOG'), ('MONITORING'), ('MESSAGE_BROKER'), ('SERVER')) AS p(permission)
WHERE NOT a.super_admin AND NOT a.deleted;
