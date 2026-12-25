# One-shot Vault Agent: renders the off-site backup secrets from secret/uni-journey/offsite into
# three volumes, one per consumer, then exits (docker/backup/compose.yaml):
#   /vault/secrets/garage      rpc_secret                 -> garage
#   /vault/secrets/pgbackrest  repo2.conf (pgBackRest)    -> postgres (archive-push), pgbackrest
#   /vault/secrets/rclone      rclone.env                 -> offsite-copy
# The S3 keys exist only after docker/backup/setup-offsite.ps1 created them in Garage: until then
# repo2.conf and rclone.env are rendered empty, so pgBackRest has no repo2 and nothing fails.

vault {
  address = "https://vault:8200"
  ca_cert = "/vault/tls/ca.crt"
}

auto_auth {
  method "approle" {
    config = {
      role_id_file_path                   = "/vault/approle/role-id"
      secret_id_file_path                 = "/vault/approle/secret-id"
      remove_secret_id_file_after_reading = false
    }
  }
}

exit_after_auth = true

template_config {
  exit_on_retry_failure = true
}

# Garage refuses a secret file that others can read; it runs as root, so 0400 is enough.
template {
  contents             = "{{ with secret \"secret/data/uni-journey/offsite\" }}{{ .Data.data.garage_rpc_secret }}{{ end }}"
  destination          = "/vault/secrets/garage/rpc_secret"
  perms                = "0400"
  error_on_missing_key = true
}

# Read from /etc/pgbackrest/conf.d by every pgBackRest command, as the postgres user (uid 70):
# readable by all, like the postgres-secrets files; the volume is mounted only where needed.
template {
  contents    = <<-EOT
  {{- with secret "secret/data/uni-journey/offsite" -}}
  {{- if .Data.data.pgbackrest_s3_key_id -}}
  # Rendered by offsite-secrets from Vault: do not edit. repo2 = the off-site copy (Garage over
  # TLS), encrypted on this side with AES-256 before it leaves.
  [global]
  repo2-type=s3
  repo2-path=/uni-journey
  repo2-s3-bucket=unijourney-pgbackrest
  repo2-s3-endpoint=s3.unijourney.internal
  repo2-storage-port=3443
  repo2-s3-region=garage
  repo2-s3-uri-style=path
  repo2-storage-ca-file=/etc/pgbackrest/tls/ca.crt
  repo2-retention-full=4
  repo2-cipher-type=aes-256-cbc
  repo2-cipher-pass={{ .Data.data.pgbackrest_cipher_pass }}
  repo2-s3-key={{ .Data.data.pgbackrest_s3_key_id }}
  repo2-s3-key-secret={{ .Data.data.pgbackrest_s3_secret }}
  {{ end -}}
  {{- end -}}
  EOT
  destination = "/vault/secrets/pgbackrest/repo2.conf"
  perms       = "0444"
}

template {
  contents    = <<-EOT
  {{- with secret "secret/data/uni-journey/offsite" -}}
  {{- if .Data.data.files_s3_key_id -}}
  FILES_S3_KEY_ID='{{ .Data.data.files_s3_key_id }}'
  FILES_S3_SECRET='{{ .Data.data.files_s3_secret }}'
  RCLONE_CRYPT_PASSWORD='{{ .Data.data.rclone_crypt_password }}'
  RCLONE_CRYPT_SALT='{{ .Data.data.rclone_crypt_salt }}'
  {{ end -}}
  {{- end -}}
  EOT
  destination = "/vault/secrets/rclone/rclone.env"
  perms       = "0400"
}
