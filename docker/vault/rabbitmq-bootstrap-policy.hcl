# Policy attached to the rabbitmq-bootstrap AppRole (used only by the rabbitmq-secrets Vault Agent).
path "secret/data/uni-journey/rabbitmq" {
  capabilities = ["read"]
}
