# Policy attached to the uni-journey-backend AppRole (used by the Vault Proxy, hence by the backend).

# Static application secrets (mail, OAuth2, DB_URL, ...).
path "secret/data/uni-journey/backend" {
  capabilities = ["read"]
}

# Redis user and Sentinel password (REDIS_USERNAME / REDIS_PASSWORD / REDIS_SENTINEL_PASSWORD).
# Not redis-internal: replication, Sentinel-to-node and exporter passwords stay with the agent.
path "secret/data/uni-journey/redis" {
  capabilities = ["read"]
}

# RabbitMQ user for the STOMP broker relay (RABBITMQ_STOMP_USERNAME / RABBITMQ_STOMP_PASSWORD).
path "secret/data/uni-journey/rabbitmq" {
  capabilities = ["read"]
}

# Dynamic PostgreSQL credentials (database secrets engine, role uni-journey-backend).
path "database/creds/uni-journey-backend" {
  capabilities = ["read"]
}

# Spring Cloud Vault renews the credentials lease while the app runs and revokes it on shutdown.
path "sys/leases/renew" {
  capabilities = ["update"]
}

path "sys/leases/revoke" {
  capabilities = ["update"]
}
