package br.com.oficinamecanica.autenticacao.application;

import br.com.oficinamecanica.autenticacao.domain.Documento;

public interface EmissorDeToken {

    TokenDeCliente emitir(Documento documento);
}
