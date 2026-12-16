package br.com.oficinamecanica.autenticacao.infrastructure;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Registro em JSON")
class RegistroJsonTest {

    @Test
    @DisplayName("deve escrever uma linha JSON com o id da requisicao e o documento mascarado")
    void deveEscreverUmaLinhaJson() {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();

        new RegistroJson(new PrintStream(saida, true, StandardCharsets.UTF_8))
                .registrar("ID-1", "autenticacao", "autenticado", "10433218100");

        assertThat(saida.toString(StandardCharsets.UTF_8).strip()).isEqualTo(
                "{\"requisicao_id\":\"ID-1\",\"evento\":\"autenticacao\",\"resultado\":\"autenticado\",\"documento\":\"*********00\"}");
    }

    @Test
    @DisplayName("deve mostrar so os dois ultimos digitos do documento")
    void deveMostrarSoOsDoisUltimosDigitos() {
        assertThat(RegistroJson.mascarar("10433218100")).isEqualTo("*********00");
        assertThat(RegistroJson.mascarar("31034131000113")).isEqualTo("************13");
    }

    @Test
    @DisplayName("deve mascarar inteiro o que for curto ou ausente")
    void deveMascararCurtoOuAusente() {
        assertThat(RegistroJson.mascarar(null)).isEqualTo("**");
        assertThat(RegistroJson.mascarar("12")).isEqualTo("**");
    }
}
