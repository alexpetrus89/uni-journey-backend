# Used once by docker/vault/migrate-to-raft.ps1 (`vault operator migrate`): copies every key of the
# old "file" storage (volume vault_vault_data, mounted read-write at /vault/legacy-file only for the
# migration) into the Raft storage of the vault_raft_data volume. Keys and data are copied
# encrypted: the unseal keys and the root token stay the same.
storage_source "file" {
  path = "/vault/legacy-file"
}

storage_destination "raft" {
  path    = "/vault/file"
  node_id = "vault-1"
}

cluster_addr = "http://vault:8201"
