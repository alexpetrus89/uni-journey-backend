# Policy attached to the postgres-bootstrap AppRole (used only by the postgres-secrets Vault Agent).
# The Postgres bootstrap superuser credentials live here, NOT in secret/uni-journey/backend:
# the backend must never be able to read them.
path "secret/data/uni-journey/postgres-admin" {
  capabilities = ["read"]
}
