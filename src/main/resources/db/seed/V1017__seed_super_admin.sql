-- ============================================================
-- V1017 (dev seed): the seeded admin (admin@unijourney.test) is the super admin
--
-- V22 runs before the seeds on an empty database, when there is no admin yet: the seeded one
-- becomes the super admin here (unless another live super admin exists already).
-- His password is no longer the shared test one: a 32-character password, kept outside the
-- repositories (the file the developer received); only its bcrypt hash is here.
-- ============================================================

UPDATE people.admins
SET super_admin = true
WHERE id = '11111111-1111-1111-1111-111111111111'
AND NOT deleted
AND NOT EXISTS (SELECT 1 FROM people.admins a WHERE a.super_admin AND NOT a.deleted);

-- the super admin's permissions are implicit
DELETE FROM people.admin_permissions
WHERE admin_id IN (SELECT id FROM people.admins WHERE super_admin);

UPDATE auth.credentials
SET password = '$2a$12$B1KSofupevdWmkChJ6kZfeI.k0ZOt4CcU3g.fVjKBxH91mxapRHoG',
    locked = false,
    failed_login_attempts = 0,
    last_failed_login = NULL
WHERE user_id = '11111111-1111-1111-1111-111111111111';

INSERT INTO auth.password_history (credentials, encoded_password, changed_at)
SELECT user_id, password, NOW()
FROM auth.credentials
WHERE user_id = '11111111-1111-1111-1111-111111111111'
AND NOT EXISTS (
    SELECT 1 FROM auth.password_history ph
    WHERE ph.credentials = auth.credentials.user_id
    AND ph.encoded_password = auth.credentials.password
);
