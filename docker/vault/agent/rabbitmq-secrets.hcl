# One-shot Vault Agent: renders rabbitmq.conf (broker user from secret/uni-journey/rabbitmq)
# into the rabbitmq_config volume, then exits. RabbitMQ starts only after it completed
# (depends_on: service_completed_successfully).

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

# Render the template once and exit (no long-running agent).
exit_after_auth = true

template_config {
  exit_on_retry_failure = true
}

template {
  source               = "/vault/templates/rabbitmq.conf.ctmpl"
  destination          = "/vault/secrets/10-unijourney.conf"
  perms                = "0444"
  error_on_missing_key = true
}
