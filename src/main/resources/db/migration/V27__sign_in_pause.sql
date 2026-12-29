-- Wrong passwords pause the sign-ins to an account for a while (SignInPause, module user)
-- instead of locking it until somebody intervenes: the lock becomes the time at which it ends.
ALTER TABLE auth.credentials ADD COLUMN locked_until timestamptz;

-- Accounts locked under the old rule can sign in again; their failures in a row still count.
UPDATE auth.credentials SET locked = false WHERE locked;

-- Not read any more. It stays because the dev seeds already applied write it: dropping it
-- would break them on a new database, where they run after this migration.
ALTER TABLE auth.credentials ALTER COLUMN locked SET DEFAULT false;
COMMENT ON COLUMN auth.credentials.locked IS 'Unused since V27, kept for the seeds: see locked_until';
COMMENT ON COLUMN auth.credentials.locked_until IS 'End of the pause on password sign-ins, null without one';
