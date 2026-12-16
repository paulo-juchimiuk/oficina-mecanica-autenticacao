package br.com.oficinamecanica.autenticacao.application;

import br.com.oficinamecanica.autenticacao.domain.Cliente;
import br.com.oficinamecanica.autenticacao.domain.Documento;
import br.com.oficinamecanica.autenticacao.domain.DocumentoInvalidoException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Autenticar o cliente pelo documento")
class AutenticarClienteUseCaseTest {

    private static final String CPF_ATIVO = "10433218100";
    private static final String CNPJ_INATIVO = "31034131000113";
    private static final String CPF_NAO_CADASTRADO = "52998224725";
    private static final Instant EXPIRA_EM = Instant.parse("2026-12-15T17:00:00Z");

    private final ClienteGateway clientes = documento -> Optional.ofNullable(Map.of(
            CPF_ATIVO, new Cliente(new Documento(CPF_ATIVO), true),
            CNPJ_INATIVO, new Cliente(new Documento(CNPJ_INATIVO), false)).get(documento.numero()));
    private final EmissorDeToken emissor = documento -> new TokenDeCliente("token-de-" + documento.numero(), EXPIRA_EM);
    private final AutenticarClienteUseCase autenticacao = new AutenticarClienteUseCase(clientes, emissor);

    @Test
    @DisplayName("deve emitir o token do cliente cadastrado e ativo")
    void deveEmitirTokenDoClienteAtivo() {
        TokenDeCliente token = autenticacao.autenticar(CPF_ATIVO);

        assertThat(token.valor()).isEqualTo("token-de-" + CPF_ATIVO);
        assertThat(token.expiraEm()).isEqualTo(EXPIRA_EM);
    }

    @Test
    @DisplayName("deve recusar documento invalido antes de consultar o banco")
    void deveRecusarDocumentoInvalido() {
        ClienteGateway bancoQueNaoPodeSerConsultado = documento -> {
            throw new AssertionError("o banco nao deveria ser consultado");
        };

        assertThatThrownBy(() -> new AutenticarClienteUseCase(bancoQueNaoPodeSerConsultado, emissor).autenticar("111"))
                .isInstanceOf(DocumentoInvalidoException.class);
    }

    @Test
    @DisplayName("deve recusar documento valido sem cliente cadastrado")
    void deveRecusarClienteNaoCadastrado() {
        assertThatThrownBy(() -> autenticacao.autenticar(CPF_NAO_CADASTRADO))
                .isInstanceOf(ClienteNaoCadastradoException.class);
    }

    @Test
    @DisplayName("deve recusar cliente inativo, sem emitir token")
    void deveRecusarClienteInativo() {
        assertThatThrownBy(() -> autenticacao.autenticar(CNPJ_INATIVO))
                .isInstanceOf(ClienteInativoException.class);
    }
}
