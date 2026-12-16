package br.com.oficinamecanica.autenticacao.application;

public interface VerificadorDeToken {

    boolean valido(String token);
}
