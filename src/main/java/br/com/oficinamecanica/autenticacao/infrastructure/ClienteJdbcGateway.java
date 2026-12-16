package br.com.oficinamecanica.autenticacao.infrastructure;

import br.com.oficinamecanica.autenticacao.application.ClienteGateway;
import br.com.oficinamecanica.autenticacao.domain.Cliente;
import br.com.oficinamecanica.autenticacao.domain.Documento;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

class ClienteJdbcGateway implements ClienteGateway {

    private static final String CONSULTA = "select ativo from cliente where documento = ?";

    private final FonteDeConexoes conexoes;

    ClienteJdbcGateway(FonteDeConexoes conexoes) {
        this.conexoes = conexoes;
    }

    @Override
    public Optional<Cliente> buscarPorDocumento(Documento documento) {
        try (Connection conexao = conexoes.abrir();
             PreparedStatement consulta = conexao.prepareStatement(CONSULTA)) {
            consulta.setString(1, documento.numero());
            return clienteDoResultado(consulta.executeQuery(), documento);
        } catch (SQLException falha) {
            throw new ConsultaDeClienteException(falha);
        }
    }

    private static Optional<Cliente> clienteDoResultado(ResultSet resultado, Documento documento) throws SQLException {
        try (resultado) {
            if (!resultado.next()) {
                return Optional.empty();
            }
            return Optional.of(new Cliente(documento, resultado.getBoolean("ativo")));
        }
    }
}
