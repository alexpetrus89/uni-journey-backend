-- ============================================================
-- V1016 (dev seed): fictional usernames for the first seeded accounts
--
-- V1002 and V1006 now seed the admin and the first student with
-- addresses on the reserved .test domain, so a fresh database already
-- has them. A database seeded before keeps the old usernames (those
-- inserts are ON CONFLICT DO NOTHING): rename them here, by id.
-- ============================================================

UPDATE auth.users
SET username = 'admin@unijourney.test', updated_at = NOW()
WHERE id = '11111111-1111-1111-1111-111111111111'
  AND username <> 'admin@unijourney.test'
  AND NOT EXISTS (SELECT 1 FROM auth.users WHERE username = 'admin@unijourney.test');

UPDATE auth.users
SET username = 'brant.bjork@unijourney.test', updated_at = NOW()
WHERE id = '44444444-4444-4444-4444-444444444444'
  AND username <> 'brant.bjork@unijourney.test'
  AND NOT EXISTS (SELECT 1 FROM auth.users WHERE username = 'brant.bjork@unijourney.test');
