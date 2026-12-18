ui = true

listener "tcp" {
  address         = "0.0.0.0:8200"
  cluster_address = "0.0.0.0:8201"
  # TLS (HTTPS phase C1): certificate from the dev CA, docker/tls/new-dev-certs.ps1
  tls_cert_file   = "/vault/tls/vault.crt"
  tls_key_file    = "/vault/tls/vault.key"
  tls_min_version = "tls13"
}

# Integrated Storage (Raft), single node: the storage HashiCorp recommends, with snapshots for the
# backups (vault-backup service) and room for more nodes later. Until December 2026 this was the
# "file" storage: an existing installation is moved once with docker/vault/migrate-to-raft.ps1
# (start.ps1 tells you when).
storage "raft" {
  path    = "/vault/file"
  node_id = "vault-1"
}

api_addr     = "https://vault:8200"
cluster_addr = "https://vault:8201"

# Recommended with Integrated Storage: mlock would also pin the memory-mapped Raft database, which
# can use all the memory. Swap stays off in the Docker Desktop VM anyway.
disable_mlock = true
