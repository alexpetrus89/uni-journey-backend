# One-shot Vault Agent: renders the Postgres bootstrap superuser credentials from
# secret/uni-journey/postgres-admin into the postgres_secrets volume, then exits.
# Postgres starts only after it completed (depends_on: service_completed_successfully).

vault {
  address = "https://vault:8200"
  # verify Vault's certificate with the dev CA (HTTPS phase C1)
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

# Render the templates once and exit (no long-running agent).
exit_after_auth = true

template_config {
  exit_on_retry_failure = true
}

template {
  contents             = "{{ with secret \"secret/data/uni-journey/postgres-admin\" }}{{ .Data.data.username }}{{ end }}"
  destination          = "/vault/secrets/username"
  perms                = "0444"
  error_on_missing_key = true
}

template {
  contents             = "{{ with secret \"secret/data/uni-journey/postgres-admin\" }}{{ .Data.data.password }}{{ end }}"
  destination          = "/vault/secrets/password"
  perms                = "0444"
  error_on_missing_key = true
}
