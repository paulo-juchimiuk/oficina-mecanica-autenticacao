resource "random_password" "jwt_de_cliente" {
  length  = 64
  special = false
}

resource "aws_secretsmanager_secret" "jwt_de_cliente" {
  name                    = "oficina/autenticacao/jwt-segredo"
  recovery_window_in_days = 0
}

resource "aws_secretsmanager_secret_version" "jwt_de_cliente" {
  secret_id     = aws_secretsmanager_secret.jwt_de_cliente.id
  secret_string = random_password.jwt_de_cliente.result
}
