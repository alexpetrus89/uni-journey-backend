# Policy attached to the redis-bootstrap AppRole (used only by the redis-secrets Vault Agent).
path "secret/data/uni-journey/redis" {
  capabilities = ["read"]
}

path "secret/data/uni-journey/redis-internal" {
  capabilities = ["read"]
}
