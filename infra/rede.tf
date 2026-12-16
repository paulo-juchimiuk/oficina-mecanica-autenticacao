locals {
  vpc                  = local.contrato_lido["/oficina/rede/vpc-id"]
  sub_rede_do_endpoint = split(",", local.contrato_lido["/oficina/rede/sub-redes-privadas"])[0]
  porta_do_banco       = tonumber(local.contrato_lido["/oficina/banco/porta"])
  porta_do_balanceador = 80
  porta_https          = 443
}

resource "aws_security_group" "funcao" {
  name        = "${var.nome}-autenticacao"
  description = "Funcao de autenticacao, que le o banco e o Secrets Manager"
  vpc_id      = local.vpc

  tags = {
    Name = "${var.nome}-autenticacao"
  }
}

resource "aws_vpc_security_group_egress_rule" "funcao_para_o_banco" {
  security_group_id            = aws_security_group.funcao.id
  referenced_security_group_id = local.contrato_lido["/oficina/banco/sg"]
  from_port                    = local.porta_do_banco
  to_port                      = local.porta_do_banco
  ip_protocol                  = "tcp"
}

resource "aws_vpc_security_group_egress_rule" "funcao_para_o_endpoint" {
  security_group_id            = aws_security_group.funcao.id
  referenced_security_group_id = aws_security_group.endpoint.id
  from_port                    = local.porta_https
  to_port                      = local.porta_https
  ip_protocol                  = "tcp"
}

resource "aws_vpc_security_group_ingress_rule" "banco_a_partir_da_funcao" {
  security_group_id            = local.contrato_lido["/oficina/banco/sg"]
  referenced_security_group_id = aws_security_group.funcao.id
  from_port                    = local.porta_do_banco
  to_port                      = local.porta_do_banco
  ip_protocol                  = "tcp"
}

resource "aws_security_group" "endpoint" {
  name        = "${var.nome}-endpoint-segredos"
  description = "Endpoint de VPC do Secrets Manager, alcancado pela funcao"
  vpc_id      = local.vpc

  tags = {
    Name = "${var.nome}-endpoint-segredos"
  }
}

resource "aws_vpc_security_group_ingress_rule" "endpoint_a_partir_da_funcao" {
  security_group_id            = aws_security_group.endpoint.id
  referenced_security_group_id = aws_security_group.funcao.id
  from_port                    = local.porta_https
  to_port                      = local.porta_https
  ip_protocol                  = "tcp"
}

resource "aws_vpc_endpoint" "segredos" {
  vpc_id              = local.vpc
  service_name        = "com.amazonaws.${var.regiao}.secretsmanager"
  vpc_endpoint_type   = "Interface"
  private_dns_enabled = true
  subnet_ids          = [local.sub_rede_do_endpoint]
  security_group_ids  = [aws_security_group.endpoint.id]

  tags = {
    Name = "${var.nome}-segredos"
  }
}

resource "aws_security_group" "vpc_link" {
  name        = "${var.nome}-vpc-link"
  description = "VPC Link do API Gateway ate o balanceador interno"
  vpc_id      = local.vpc

  tags = {
    Name = "${var.nome}-vpc-link"
  }
}

resource "aws_vpc_security_group_egress_rule" "vpc_link_para_o_balanceador" {
  security_group_id            = aws_security_group.vpc_link.id
  referenced_security_group_id = local.contrato_lido["/oficina/balanceador/sg"]
  from_port                    = local.porta_do_balanceador
  to_port                      = local.porta_do_balanceador
  ip_protocol                  = "tcp"
}

resource "aws_vpc_security_group_ingress_rule" "balanceador_a_partir_do_vpc_link" {
  security_group_id            = local.contrato_lido["/oficina/balanceador/sg"]
  referenced_security_group_id = aws_security_group.vpc_link.id
  from_port                    = local.porta_do_balanceador
  to_port                      = local.porta_do_balanceador
  ip_protocol                  = "tcp"
}
