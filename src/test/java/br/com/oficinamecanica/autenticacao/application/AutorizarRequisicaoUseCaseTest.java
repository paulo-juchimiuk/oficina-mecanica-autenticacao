package br.com.oficinamecanica.autenticacao.application;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Autorizar a requisicao pelo cabecalho Authorization")
class AutorizarRequisicaoUseCaseTest {

    private static final String TOKEN_VALIDO = "token-valido";

    private final AutorizarRequisicaoUseCase autorizacao = new AutorizarRequisicaoUseCase(TOKEN_VALIDO::equals);

    @Test
    @DisplayName("deve autorizar o esquema Bearer com token valido")
    void deveAutorizarBearerComTokenValido() {
        assertThat(autorizacao.autorizar("Bearer " + TOKEN_VALIDO)).isTrue();
    }

    @Test
    @DisplayName("deve recusar o esquema Bearer com token invalido")
    void deveRecusarBearerComTokenInvalido() {
        assertThat(autorizacao.autorizar("Bearer outro-token")).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", TOKEN_VALIDO, "Basic " + TOKEN_VALIDO, "bearer " + TOKEN_VALIDO})
    @DisplayName("deve recusar cabecalho ausente ou fora do esquema Bearer")
    void deveRecusarCabecalhoForaDoEsquema(String cabecalho) {
        assertThat(autorizacao.autorizar(cabecalho)).isFalse();
    }
}
