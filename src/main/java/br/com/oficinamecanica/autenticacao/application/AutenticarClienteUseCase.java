package br.com.oficinamecanica.autenticacao.application;

import br.com.oficinamecanica.autenticacao.domain.Cliente;
import br.com.oficinamecanica.autenticacao.domain.Documento;

public class AutenticarClienteUseCase {

    private final ClienteGateway clientes;
    private final EmissorDeToken emissor;

    public AutenticarClienteUseCase(ClienteGateway clientes, EmissorDeToken emissor) {
        this.clientes = clientes;
        this.emissor = emissor;
    }

    public TokenDeCliente autenticar(String numeroDoDocumento) {
        Documento documento = new Documento(numeroDoDocumento);
        Cliente cliente = clientes.buscarPorDocumento(documento).orElseThrow(ClienteNaoCadastradoException::new);
        if (!cliente.ativo()) {
            throw new ClienteInativoException();
        }
        return emissor.emitir(documento);
    }
}
