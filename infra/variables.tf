variable "regiao" {
  description = "Regiao da AWS onde a funcao e o gateway sao criados"
  type        = string
  default     = "us-east-1"
}

variable "nome" {
  description = "Prefixo dos nomes da funcao, do autorizador, do gateway e dos grupos de seguranca"
  type        = string
  default     = "oficina"
}

variable "pacote" {
  description = "Caminho do jar da funcao, que o mvn package cria na raiz do repositorio"
  type        = string
  default     = "../target/autenticacao.jar"
}

variable "memoria" {
  description = "Memoria das duas funcoes, em MB; a CPU da Lambda cresce junto"
  type        = number
  default     = 2048
}

variable "dias_de_log" {
  description = "Dias de retencao dos logs das funcoes e do gateway"
  type        = number
  default     = 1
}
