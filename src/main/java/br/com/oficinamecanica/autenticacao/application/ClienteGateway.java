package br.com.oficinamecanica.autenticacao.application;

import br.com.oficinamecanica.autenticacao.domain.Cliente;
import br.com.oficinamecanica.autenticacao.domain.Documento;
import java.util.Optional;

public interface ClienteGateway {

    Optional<Cliente> buscarPorDocumento(Documento documento);
}
