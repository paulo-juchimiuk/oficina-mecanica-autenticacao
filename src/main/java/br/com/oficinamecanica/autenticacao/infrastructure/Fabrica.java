package br.com.oficinamecanica.autenticacao.infrastructure;

import br.com.oficinamecanica.autenticacao.application.AutenticarClienteUseCase;
import br.com.oficinamecanica.autenticacao.application.AutorizarRequisicaoUseCase;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.util.Properties;

final class Fabrica {

    private static final Duration VALIDADE_DO_TOKEN = Duration.ofMinutes(60);
    private static final String USUARIO_DO_BANCO = "autenticacao";
    private static final String CONEXAO_CIFRADA = "require";
    private static final String SEGUNDOS_PARA_CONECTAR = "5";

    private Fabrica() {
    }

    static AutenticarClienteUseCase autenticarCliente(Ambiente ambiente) {
        SegredosDaAws segredos = new SegredosDaAws();
        return new AutenticarClienteUseCase(
                new ClienteJdbcGateway(() -> conectar(ambiente, segredos)),
                token(ambiente, segredos));
    }

    static AutorizarRequisicaoUseCase autorizarRequisicao(Ambiente ambiente) {
        return new AutorizarRequisicaoUseCase(token(ambiente, new SegredosDaAws()));
    }

    private static TokenJwtDeCliente token(Ambiente ambiente, SegredosDaAws segredos) {
        return new TokenJwtDeCliente(
                () -> segredos.valor(ambiente.obrigatoria(Ambiente.SEGREDO_DO_JWT_ARN)),
                VALIDADE_DO_TOKEN,
                Clock.systemUTC());
    }

    private static Connection conectar(Ambiente ambiente, SegredosDaAws segredos) throws SQLException {
        String endereco = "jdbc:postgresql://" + ambiente.obrigatoria(Ambiente.ENDERECO_DO_BANCO)
                + ":" + ambiente.obrigatoria(Ambiente.PORTA_DO_BANCO)
                + "/" + ambiente.obrigatoria(Ambiente.NOME_DO_BANCO);
        Properties propriedades = new Properties();
        propriedades.setProperty("user", USUARIO_DO_BANCO);
        propriedades.setProperty("password", segredos.valor(ambiente.obrigatoria(Ambiente.SEGREDO_DO_BANCO_ARN)));
        propriedades.setProperty("sslmode", CONEXAO_CIFRADA);
        propriedades.setProperty("connectTimeout", SEGUNDOS_PARA_CONECTAR);
        return DriverManager.getConnection(endereco, propriedades);
    }
}
