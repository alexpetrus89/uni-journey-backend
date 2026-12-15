ui = true

listener "tcp" {
  address         = "0.0.0.0:8200"
  cluster_address = "0.0.0.0:8201"
  tls_disable     = true
}

# Integrated Storage (Raft), single node: the storage HashiCorp recommends, with snapshots for the
# backups (vault-backup service) and room for more nodes later. Until December 2026 this was the
# "file" storage: an existing installation is moved once with docker/vault/migrate-to-raft.ps1
# (start.ps1 tells you when).
storage "raft" {
  path    = "/vault/file"
  node_id = "vault-1"
}

api_addr     = "http://vault:8200"
cluster_addr = "http://vault:8201"

# Recommended with Integrated Storage: mlock would also pin the memory-mapped Raft database, which
# can use all the memory. Swap stays off in the Docker Desktop VM anyway.
disable_mlock = true
