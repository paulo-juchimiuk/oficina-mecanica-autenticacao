locals {
  contrato = {
    "/oficina/gateway/url"                  = aws_apigatewayv2_api.oficina.api_endpoint
    "/oficina/autenticacao/segredo-jwt-arn" = aws_secretsmanager_secret.jwt_de_cliente.arn
  }
}

resource "aws_ssm_parameter" "contrato" {
  for_each = local.contrato

  name  = each.key
  type  = "String"
  value = each.value
}
