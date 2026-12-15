# Policy attached to the vault-backup AppRole (used only by the vault-backup container):
# take Raft snapshots, nothing else. A snapshot holds every secret, but encrypted by Vault's barrier.
path "sys/storage/raft/snapshot" {
  capabilities = ["read"]
}
