output "url_do_gateway" {
  description = "Endereco do API Gateway; muda a cada subida do ambiente"
  value       = aws_apigatewayv2_api.oficina.api_endpoint
}

output "funcoes" {
  description = "Nomes das duas funcoes, com o alias que o gateway invoca"
  value       = [aws_lambda_alias.autenticacao.arn, aws_lambda_alias.autorizador.arn]
}
