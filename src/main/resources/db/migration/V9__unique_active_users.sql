-- ============================================================================
-- V9: username and tax code are unique among ACTIVE users only
--
-- Users are soft deleted (deleted = true). With plain UNIQUE constraints a
-- deleted account kept its e-mail and tax code forever, so the same person
-- could never register again. Partial unique indexes enforce uniqueness only
-- where deleted = false.
--
-- The index names match the old constraint names: PostgreSQL reports the
-- index name on a violation, so UserUniqueConstraints keeps translating it to
-- DuplicateUsernameException / DuplicateTaxCodeException.
-- ============================================================================

ALTER TABLE auth.users DROP CONSTRAINT IF EXISTS uq_user_username;
ALTER TABLE auth.users DROP CONSTRAINT IF EXISTS uq_users_tax_code;

CREATE UNIQUE INDEX uq_user_username  ON auth.users (username) WHERE deleted = false;
CREATE UNIQUE INDEX uq_users_tax_code ON auth.users (tax_code) WHERE deleted = false;
