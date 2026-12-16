package br.com.oficinamecanica.autenticacao.application;

public class ClienteInativoException extends RuntimeException {

    public ClienteInativoException() {
        super("O cadastro deste cliente esta inativo");
    }
}
