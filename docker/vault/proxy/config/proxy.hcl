vault {
  address = "https://vault:8200"
  # verify Vault's certificate with the dev CA (HTTPS phase C1)
  ca_cert = "/vault/tls/ca.crt"
}

auto_auth {
  method "approle" {
    config = {
      role_id_file_path   = "/vault/proxy/approle/role-id"
      secret_id_file_path = "/vault/proxy/approle/secret-id"
      remove_secret_id_file_after_reading = false
    }
  }
}

# Planned fix, HTTPS phase C1
# Whoever reaches this listener reads with the backend's identity (use_auto_auth_token = "force"),
# so it accepts only the backend's client certificate (mutual TLS, HTTPS phase C1.3): signed by the
# dev CA and with extended key usage clientAuth (Vault rejects server certificates here).
listener "tcp" {
  address                            = "0.0.0.0:8100"
  tls_cert_file                      = "/vault/tls/vault-proxy.crt"
  tls_key_file                       = "/vault/tls/vault-proxy.key"
  tls_min_version                    = "tls13"
  tls_client_ca_file                 = "/vault/tls/ca.crt"
  tls_require_and_verify_client_cert = true
}

# For the healthcheck and start.ps1 only: the container's own loopback, not published, so reachable
# only from inside this container (docker exec).
listener "tcp" {
  address     = "127.0.0.1:8101"
  tls_disable = true
}

api_proxy {
  use_auto_auth_token = "force"
}
