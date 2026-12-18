# One-shot Vault Agent: renders the Redis users (ACL), the node and Sentinel configurations and the
# exporter's password file into Docker volumes, then exits. The Redis containers start only after
# it completed (depends_on: service_completed_successfully). Nothing is written on the host.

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

exit_after_auth = true

template_config {
  exit_on_retry_failure = true
}

template {
  source               = "/vault/templates/users.acl.ctmpl"
  destination          = "/vault/secrets/users.acl"
  perms                = "0444"
  error_on_missing_key = true
}

template {
  source               = "/vault/templates/redis.conf.ctmpl"
  destination          = "/vault/secrets/redis.conf"
  perms                = "0444"
  error_on_missing_key = true
}

template {
  source               = "/vault/templates/sentinel.conf.ctmpl"
  destination          = "/vault/secrets/sentinel.conf"
  perms                = "0444"
  error_on_missing_key = true
}

# Separate volume: the exporter sees only its own password.
template {
  source               = "/vault/templates/exporter-passwords.json.ctmpl"
  destination          = "/vault/exporter/exporter-passwords.json"
  perms                = "0444"
  error_on_missing_key = true
}
