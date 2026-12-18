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

# Whoever reaches this listener reads with the backend's identity (use_auto_auth_token = "force"):
# the backend's static secrets and fresh Postgres credentials. It is published on 127.0.0.1 only,
# for the backend running on the host, but any process on this machine can use it.
# Planned fix, HTTPS phase C1: TLS on this listener with tls_require_and_verify_client_cert = true,
# so only the holder of the backend's client certificate gets in (mutual TLS). The lighter
# require_request_header = true would stop browser-borne calls only, and Spring Cloud Vault does
# not send X-Vault-Request while it loads the configuration, so it would lock the backend out.
listener "tcp" {
  address     = "0.0.0.0:8100"
  tls_disable = true
}

api_proxy {
  use_auto_auth_token = "force"
}
