resource "aws_cloudwatch_log_group" "gateway" {
  name              = "/aws/apigateway/${var.nome}"
  retention_in_days = var.dias_de_log
}

resource "aws_apigatewayv2_api" "oficina" {
  name          = var.nome
  protocol_type = "HTTP"
}

resource "aws_apigatewayv2_stage" "padrao" {
  api_id      = aws_apigatewayv2_api.oficina.id
  name        = "$default"
  auto_deploy = true

  access_log_settings {
    destination_arn = aws_cloudwatch_log_group.gateway.arn
    format = jsonencode({
      requestId          = "$context.requestId"
      requestTime        = "$context.requestTime"
      ip                 = "$context.identity.sourceIp"
      routeKey           = "$context.routeKey"
      status             = "$context.status"
      responseLength     = "$context.responseLength"
      integrationLatency = "$context.integrationLatency"
      integrationError   = "$context.integrationErrorMessage"
      authorizerError    = "$context.authorizer.error"
    })
  }
}

resource "aws_apigatewayv2_vpc_link" "oficina" {
  name               = var.nome
  subnet_ids         = split(",", local.contrato_lido["/oficina/rede/sub-redes"])
  security_group_ids = [aws_security_group.vpc_link.id]
}

resource "aws_apigatewayv2_integration" "aplicacao" {
  api_id                 = aws_apigatewayv2_api.oficina.id
  integration_type       = "HTTP_PROXY"
  integration_method     = "ANY"
  connection_type        = "VPC_LINK"
  connection_id          = aws_apigatewayv2_vpc_link.oficina.id
  integration_uri        = local.contrato_lido["/oficina/balanceador/listener-arn"]
  payload_format_version = "1.0"

  request_parameters = {
    "overwrite:header.X-Request-Id" = "$context.requestId"
  }
}

resource "aws_apigatewayv2_integration" "autenticacao" {
  api_id                 = aws_apigatewayv2_api.oficina.id
  integration_type       = "AWS_PROXY"
  integration_uri        = aws_lambda_alias.autenticacao.invoke_arn
  payload_format_version = "2.0"
}

resource "aws_apigatewayv2_authorizer" "cliente" {
  api_id                            = aws_apigatewayv2_api.oficina.id
  name                              = "${var.nome}-cliente"
  authorizer_type                   = "REQUEST"
  authorizer_uri                    = aws_lambda_alias.autorizador.invoke_arn
  identity_sources                  = ["$request.header.Authorization"]
  authorizer_payload_format_version = "2.0"
  enable_simple_responses           = true
  authorizer_result_ttl_in_seconds  = 300
}
