# Policy attached to the offsite-backup AppRole (used only by the offsite-secrets Vault Agent):
# Garage's RPC secret, the S3 keys of the two buckets, the pgBackRest repo2 passphrase and the
# rclone crypt passwords. The backend cannot read them.
path "secret/data/uni-journey/offsite" {
  capabilities = ["read"]
}
