locals {
  rotas_abertas_da_aplicacao = toset([
    "GET /acompanhamento.html",
    "POST /api/v1/auth/login",
    "GET /swagger-ui.html",
    "GET /swagger-ui/{proxy+}",
    "GET /v3/api-docs",
    "GET /v3/api-docs/{proxy+}",
    "ANY /api/v1/{proxy+}",
  ])
  rotas_do_cliente = toset([
    "GET /api/v1/acompanhamento/{codigo}",
    "POST /api/v1/acompanhamento/{codigo}/orcamento/aprovacao",
    "POST /api/v1/acompanhamento/{codigo}/orcamento/reprovacao",
  ])
}

resource "aws_apigatewayv2_route" "autenticacao" {
  api_id    = aws_apigatewayv2_api.oficina.id
  route_key = "POST /autenticacao"
  target    = "integrations/${aws_apigatewayv2_integration.autenticacao.id}"
}

resource "aws_apigatewayv2_route" "aplicacao" {
  for_each = local.rotas_abertas_da_aplicacao

  api_id    = aws_apigatewayv2_api.oficina.id
  route_key = each.value
  target    = "integrations/${aws_apigatewayv2_integration.aplicacao.id}"
}

resource "aws_apigatewayv2_route" "cliente" {
  for_each = local.rotas_do_cliente

  api_id             = aws_apigatewayv2_api.oficina.id
  route_key          = each.value
  target             = "integrations/${aws_apigatewayv2_integration.aplicacao.id}"
  authorization_type = "CUSTOM"
  authorizer_id      = aws_apigatewayv2_authorizer.cliente.id
}
