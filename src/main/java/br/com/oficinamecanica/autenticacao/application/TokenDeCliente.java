package br.com.oficinamecanica.autenticacao.application;

import java.time.Instant;

public record TokenDeCliente(String valor, Instant expiraEm) {
}
