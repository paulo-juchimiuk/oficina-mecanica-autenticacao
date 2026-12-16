package br.com.oficinamecanica.autenticacao.infrastructure;

import java.util.Map;

class Ambiente {

    static final String SEGREDO_DO_JWT_ARN = "SEGREDO_DO_JWT_ARN";
    static final String SEGREDO_DO_BANCO_ARN = "SEGREDO_DO_BANCO_ARN";
    static final String ENDERECO_DO_BANCO = "ENDERECO_DO_BANCO";
    static final String PORTA_DO_BANCO = "PORTA_DO_BANCO";
    static final String NOME_DO_BANCO = "NOME_DO_BANCO";

    private final Map<String, String> variaveis;

    Ambiente(Map<String, String> variaveis) {
        this.variaveis = variaveis;
    }

    String obrigatoria(String nome) {
        String valor = variaveis.get(nome);
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException("Variavel de ambiente ausente: " + nome);
        }
        return valor;
    }
}
