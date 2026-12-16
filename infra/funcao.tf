locals {
  funcoes = {
    autenticacao = {
      nome    = "${var.nome}-autenticacao"
      handler = "br.com.oficinamecanica.autenticacao.infrastructure.AutenticarClienteHandler::handleRequest"
    }
    autorizador = {
      nome    = "${var.nome}-autorizador"
      handler = "br.com.oficinamecanica.autenticacao.infrastructure.AutorizadorHandler::handleRequest"
    }
  }
  segredos_lidos = {
    autenticacao = [aws_secretsmanager_secret.jwt_de_cliente.arn, local.contrato_lido["/oficina/banco/segredo-autenticacao-arn"]]
    autorizador  = [aws_secretsmanager_secret.jwt_de_cliente.arn]
  }
  politica_de_execucao = {
    autenticacao = "arn:aws:iam::aws:policy/service-role/AWSLambdaVPCAccessExecutionRole"
    autorizador  = "arn:aws:iam::aws:policy/service-role/AWSLambdaBasicExecutionRole"
  }
}

resource "aws_iam_role" "funcao" {
  for_each = local.funcoes

  name = each.value.nome

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect    = "Allow"
        Principal = { Service = "lambda.amazonaws.com" }
        Action    = "sts:AssumeRole"
      }
    ]
  })
}

resource "aws_iam_role_policy_attachment" "execucao" {
  for_each = local.funcoes

  role       = aws_iam_role.funcao[each.key].name
  policy_arn = local.politica_de_execucao[each.key]
}

resource "aws_iam_role_policy" "segredos" {
  for_each = local.funcoes

  name = "leitura-de-segredos"
  role = aws_iam_role.funcao[each.key].id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect   = "Allow"
        Action   = "secretsmanager:GetSecretValue"
        Resource = local.segredos_lidos[each.key]
      }
    ]
  })
}

resource "aws_cloudwatch_log_group" "funcao" {
  for_each = local.funcoes

  name              = "/aws/lambda/${each.value.nome}"
  retention_in_days = var.dias_de_log
}

resource "aws_lambda_function" "autenticacao" {
  function_name    = local.funcoes.autenticacao.nome
  role             = aws_iam_role.funcao["autenticacao"].arn
  runtime          = "java25"
  handler          = local.funcoes.autenticacao.handler
  filename         = var.pacote
  source_code_hash = filebase64sha256(var.pacote)
  memory_size      = var.memoria
  timeout          = 30
  publish          = true

  snap_start {
    apply_on = "PublishedVersions"
  }

  vpc_config {
    subnet_ids         = split(",", local.contrato_lido["/oficina/rede/sub-redes-privadas"])
    security_group_ids = [aws_security_group.funcao.id]
  }

  environment {
    variables = {
      SEGREDO_DO_JWT_ARN   = aws_secretsmanager_secret.jwt_de_cliente.arn
      SEGREDO_DO_BANCO_ARN = local.contrato_lido["/oficina/banco/segredo-autenticacao-arn"]
      ENDERECO_DO_BANCO    = local.contrato_lido["/oficina/banco/endereco"]
      PORTA_DO_BANCO       = local.contrato_lido["/oficina/banco/porta"]
      NOME_DO_BANCO        = local.contrato_lido["/oficina/banco/nome"]
    }
  }

  depends_on = [
    aws_cloudwatch_log_group.funcao,
    aws_iam_role_policy_attachment.execucao,
    aws_iam_role_policy.segredos,
  ]
}

resource "aws_lambda_function" "autorizador" {
  function_name    = local.funcoes.autorizador.nome
  role             = aws_iam_role.funcao["autorizador"].arn
  runtime          = "java25"
  handler          = local.funcoes.autorizador.handler
  filename         = var.pacote
  source_code_hash = filebase64sha256(var.pacote)
  memory_size      = var.memoria
  timeout          = 30
  publish          = true

  snap_start {
    apply_on = "PublishedVersions"
  }

  environment {
    variables = {
      SEGREDO_DO_JWT_ARN = aws_secretsmanager_secret.jwt_de_cliente.arn
    }
  }

  depends_on = [
    aws_cloudwatch_log_group.funcao,
    aws_iam_role_policy_attachment.execucao,
    aws_iam_role_policy.segredos,
  ]
}

resource "aws_lambda_alias" "autenticacao" {
  name             = "atual"
  function_name    = aws_lambda_function.autenticacao.function_name
  function_version = aws_lambda_function.autenticacao.version
}

resource "aws_lambda_alias" "autorizador" {
  name             = "atual"
  function_name    = aws_lambda_function.autorizador.function_name
  function_version = aws_lambda_function.autorizador.version
}

resource "aws_lambda_permission" "autenticacao" {
  statement_id  = "gateway-invoca-autenticacao"
  action        = "lambda:InvokeFunction"
  function_name = aws_lambda_function.autenticacao.function_name
  qualifier     = aws_lambda_alias.autenticacao.name
  principal     = "apigateway.amazonaws.com"
  source_arn    = "${aws_apigatewayv2_api.oficina.execution_arn}/*/*/autenticacao"
}

resource "aws_lambda_permission" "autorizador" {
  statement_id  = "gateway-invoca-autorizador"
  action        = "lambda:InvokeFunction"
  function_name = aws_lambda_function.autorizador.function_name
  qualifier     = aws_lambda_alias.autorizador.name
  principal     = "apigateway.amazonaws.com"
  source_arn    = "${aws_apigatewayv2_api.oficina.execution_arn}/authorizers/${aws_apigatewayv2_authorizer.cliente.id}"
}
