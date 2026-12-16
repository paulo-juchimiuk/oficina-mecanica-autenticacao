package br.com.oficinamecanica.autenticacao.application;

public class AutorizarRequisicaoUseCase {

    private static final String PREFIXO = "Bearer ";

    private final VerificadorDeToken verificador;

    public AutorizarRequisicaoUseCase(VerificadorDeToken verificador) {
        this.verificador = verificador;
    }

    public boolean autorizar(String cabecalhoDeAutorizacao) {
        if (cabecalhoDeAutorizacao == null || !cabecalhoDeAutorizacao.startsWith(PREFIXO)) {
            return false;
        }
        return verificador.valido(cabecalhoDeAutorizacao.substring(PREFIXO.length()));
    }
}
