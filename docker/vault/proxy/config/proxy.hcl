vault {
  address = "http://unijourney-vault:8200"
}

auto_auth {
  method "approle" {
    config = {
      role_id_file_path   = "/vault/proxy/approle/role-id"
      secret_id_file_path = "/vault/proxy/approle/secret-id"
    }
  }
}

listener "tcp" {
  address     = "0.0.0.0:8100"
  tls_disable = true
}

api_proxy {
  use_auto_auth_token = "force"
}
