-- ============================================================================
-- V17: password reset tokens are stored as SHA-256 hashes
--
-- The column held the token that the e-mail link carries: anyone reading the
-- table (or a backup) could reset the password of any account with a pending
-- reset. Now only the hex SHA-256 of the token is stored; the link keeps the
-- token itself. Pending tokens stay valid: they are hashed in place.
-- ============================================================================

UPDATE auth.password_reset_tokens
   SET token = encode(sha256(convert_to(token, 'UTF8')), 'hex');

ALTER TABLE auth.password_reset_tokens RENAME COLUMN token TO token_hash;
ALTER TABLE auth.password_reset_tokens RENAME CONSTRAINT uq_password_reset_tokens_token TO uq_password_reset_tokens_token_hash;
