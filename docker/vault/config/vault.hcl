ui = true

listener "tcp" {
  address         = "0.0.0.0:8200"
  cluster_address = "0.0.0.0:8201"
  tls_disable     = true
}

storage "file" {
  path = "/vault/file"
}

api_addr = "http://127.0.0.1:8200"