locals {
  parametros_lidos = toset([
    "/oficina/rede/vpc-id",
    "/oficina/rede/sub-redes",
    "/oficina/rede/sub-redes-privadas",
    "/oficina/balanceador/listener-arn",
    "/oficina/balanceador/sg",
    "/oficina/banco/endereco",
    "/oficina/banco/porta",
    "/oficina/banco/nome",
    "/oficina/banco/sg",
    "/oficina/banco/segredo-autenticacao-arn",
  ])
  contrato_lido = { for nome, parametro in data.aws_ssm_parameter.lido : nome => parametro.insecure_value }
}

data "aws_ssm_parameter" "lido" {
  for_each = local.parametros_lidos

  name = each.value
}
