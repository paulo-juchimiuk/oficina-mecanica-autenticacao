package br.com.oficinamecanica.autenticacao.infrastructure;

class CorpoInvalidoException extends RuntimeException {

    CorpoInvalidoException() {
        super("O corpo deve ser um JSON com o campo documento");
    }
}
