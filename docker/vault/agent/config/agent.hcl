vault {
  address = "http://unijourney-vault:8200"
}

auto_auth {
  method "approle" {
    config = {
      role_id_file_path   = "/vault/agent/approle/role-id"
      secret_id_file_path = "/vault/agent/approle/secret-id"
    }
  }

  sink "file" {
    config = {
      path = "/vault/agent/approle/token"
    }
  }
}