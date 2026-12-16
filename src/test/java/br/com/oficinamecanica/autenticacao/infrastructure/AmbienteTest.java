package br.com.oficinamecanica.autenticacao.infrastructure;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Variaveis de ambiente da funcao")
class AmbienteTest {

    @Test
    @DisplayName("deve devolver a variavel presente")
    void deveDevolverAVariavelPresente() {
        assertThat(new Ambiente(Map.of("NOME_DO_BANCO", "oficina")).obrigatoria("NOME_DO_BANCO")).isEqualTo("oficina");
    }

    @Test
    @DisplayName("deve falhar com o nome da variavel ausente ou vazia")
    void deveFalharComVariavelAusente() {
        assertThatThrownBy(() -> new Ambiente(Map.of()).obrigatoria("NOME_DO_BANCO"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("NOME_DO_BANCO");
        assertThatThrownBy(() -> new Ambiente(Map.of("NOME_DO_BANCO", " ")).obrigatoria("NOME_DO_BANCO"))
                .isInstanceOf(IllegalStateException.class);
    }
}
