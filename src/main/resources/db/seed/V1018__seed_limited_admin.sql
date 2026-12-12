-- ============================================================
-- V1018 (dev seed): an ordinary administrator, to try the permissions
--
-- ops.admin@unijourney.test (Laura Conti), shared test password UniJourney2026!
-- (same hash as V1002). Panels: students, professors, accounts, blocked IPs, audit log,
-- monitoring, message broker. Not: account creation, server, the admins, Vault (the super
-- admin's). The end-to-end tests sign in with this account.
-- ============================================================

INSERT INTO auth.users (id, username, first_name, last_name, dob, tax_code, phone,
                        street, city, country, zip_code, deleted, created_at, updated_at, version)
VALUES ('adadadad-0000-4000-8000-000000000001', 'ops.admin@unijourney.test', 'Laura', 'Conti', '1986-09-12',
        'CNTLRA86P52A662K', '+39 080 5550101', 'Via Sparano 10', 'Bari', 'Italy', '70121',
        false, NOW(), NOW(), 0)
ON CONFLICT DO NOTHING;

INSERT INTO auth.user_roles (user_id, role)
VALUES ('adadadad-0000-4000-8000-000000000001', 'ADMIN')
ON CONFLICT DO NOTHING;

INSERT INTO auth.credentials (user_id, password, enabled, locked, credentials_expiration_date,
                              failed_login_attempts, last_failed_login)
VALUES ('adadadad-0000-4000-8000-000000000001',
        '$2a$12$VRTzc/4.xoSeIcLNbw412e/BZbT7CkRGio8iZCt1wILsVeuCX7D/2',
        true, false, '2090-01-01', 0, NULL)
ON CONFLICT DO NOTHING;

INSERT INTO auth.password_history (credentials, encoded_password, changed_at)
SELECT user_id, password, NOW()
FROM auth.credentials
WHERE user_id = 'adadadad-0000-4000-8000-000000000001'
AND NOT EXISTS (
    SELECT 1 FROM auth.password_history ph
    WHERE ph.credentials = auth.credentials.user_id
    AND ph.encoded_password = auth.credentials.password
);

INSERT INTO people.admins (id, admin_code)
VALUES ('adadadad-0000-4000-8000-000000000001', 'ADMOP12QR34')
ON CONFLICT DO NOTHING;

INSERT INTO people.admin_permissions (admin_id, permission)
SELECT 'adadadad-0000-4000-8000-000000000001', p.permission
FROM (VALUES ('STUDENTS'), ('PROFESSORS'), ('ACCOUNTS'), ('BLOCKED_IPS'), ('AUDIT_LOG'),
             ('MONITORING'), ('MESSAGE_BROKER')) AS p(permission)
WHERE NOT EXISTS (SELECT 1 FROM people.admins a WHERE a.id = 'adadadad-0000-4000-8000-000000000001' AND a.super_admin)
ON CONFLICT DO NOTHING;
