package br.com.oficinamecanica.autenticacao.infrastructure;

class ConsultaDeClienteException extends RuntimeException {

    ConsultaDeClienteException(Throwable causa) {
        super("Falha ao consultar o cliente no banco", causa);
    }
}
