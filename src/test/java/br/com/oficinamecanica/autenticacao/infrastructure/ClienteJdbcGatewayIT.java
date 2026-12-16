package br.com.oficinamecanica.autenticacao.infrastructure;

import br.com.oficinamecanica.autenticacao.domain.Cliente;
import br.com.oficinamecanica.autenticacao.domain.Documento;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
@DisplayName("Consulta do cliente no PostgreSQL com o papel so de leitura")
class ClienteJdbcGatewayIT {

    private static final String SENHA_DO_PAPEL = "senha-do-papel-de-leitura";

    @Container
    private static final PostgreSQLContainer BANCO = new PostgreSQLContainer("postgres:18-alpine");

    @BeforeAll
    static void criarTabelaEPapel() throws SQLException {
        try (Connection conexao = DriverManager.getConnection(BANCO.getJdbcUrl(), BANCO.getUsername(), BANCO.getPassword());
             Statement comando = conexao.createStatement()) {
            comando.execute("CREATE TABLE cliente (id UUID PRIMARY KEY, documento VARCHAR(14) NOT NULL UNIQUE, ativo BOOLEAN NOT NULL DEFAULT TRUE)");
            comando.execute("INSERT INTO cliente VALUES ('c0000000-0000-4000-8000-000000000001', '10433218100', true), "
                    + "('c0000000-0000-4000-8000-000000000005', '31034131000113', false)");
            comando.execute("CREATE ROLE autenticacao LOGIN PASSWORD '" + SENHA_DO_PAPEL + "'");
            comando.execute("GRANT SELECT ON cliente TO autenticacao");
        }
    }

    private final ClienteJdbcGateway clientes = new ClienteJdbcGateway(
            () -> DriverManager.getConnection(BANCO.getJdbcUrl(), "autenticacao", SENHA_DO_PAPEL));

    @Test
    @DisplayName("deve encontrar o cliente ativo")
    void deveEncontrarClienteAtivo() {
        assertThat(clientes.buscarPorDocumento(new Documento("10433218100")))
                .contains(new Cliente(new Documento("10433218100"), true));
    }

    @Test
    @DisplayName("deve encontrar o cliente inativo, com o status")
    void deveEncontrarClienteInativo() {
        assertThat(clientes.buscarPorDocumento(new Documento("31034131000113")))
                .contains(new Cliente(new Documento("31034131000113"), false));
    }

    @Test
    @DisplayName("deve devolver vazio para documento sem cadastro")
    void deveDevolverVazioSemCadastro() {
        assertThat(clientes.buscarPorDocumento(new Documento("52998224725"))).isEqualTo(Optional.empty());
    }

    @Test
    @DisplayName("deve transformar a falha de conexao em falha da consulta")
    void deveTransformarFalhaDeConexao() {
        ClienteJdbcGateway semBanco = new ClienteJdbcGateway(() -> {
            throw new SQLException("conexao recusada");
        });

        assertThatThrownBy(() -> semBanco.buscarPorDocumento(new Documento("10433218100")))
                .isInstanceOf(ConsultaDeClienteException.class);
    }
}
