package br.com.oficinamecanica.autenticacao.application;

public class ClienteNaoCadastradoException extends RuntimeException {

    public ClienteNaoCadastradoException() {
        super("Nenhum cliente cadastrado com este documento");
    }
}
