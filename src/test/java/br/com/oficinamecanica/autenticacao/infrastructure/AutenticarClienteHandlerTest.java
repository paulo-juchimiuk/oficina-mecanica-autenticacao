package br.com.oficinamecanica.autenticacao.infrastructure;

import br.com.oficinamecanica.autenticacao.application.AutenticarClienteUseCase;
import br.com.oficinamecanica.autenticacao.application.ClienteGateway;
import br.com.oficinamecanica.autenticacao.domain.Cliente;
import br.com.oficinamecanica.autenticacao.domain.Documento;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.amazonaws.services.lambda.runtime.tests.EventLoader;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Handler POST /autenticacao")
class AutenticarClienteHandlerTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String SEGREDO = "segredo-de-teste-da-autenticacao-com-mais-de-trinta-e-dois-bytes";
    private static final String CPF_ATIVO = "10433218100";
    private static final String CNPJ_INATIVO = "31034131000113";
    private static final String CPF_NAO_CADASTRADO = "52998224725";
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-15T16:00:00Z"), ZoneOffset.UTC);

    private final ByteArrayOutputStream log = new ByteArrayOutputStream();
    private final TokenJwtDeCliente tokens = new TokenJwtDeCliente(() -> SEGREDO, Duration.ofMinutes(60), RELOGIO);
    private final ClienteGateway clientes = documento -> Optional.ofNullable(Map.of(
            CPF_ATIVO, new Cliente(new Documento(CPF_ATIVO), true),
            CNPJ_INATIVO, new Cliente(new Documento(CNPJ_INATIVO), false)).get(documento.numero()));

    @Test
    @DisplayName("deve devolver 200 com o token do cliente ativo, valido para o autorizador")
    void deveDevolverTokenDoClienteAtivo() throws Exception {
        APIGatewayV2HTTPResponse resposta = chamar(handler(clientes), corpo(CPF_ATIVO));

        JsonNode corpo = JSON.readTree(resposta.getBody());
        assertThat(resposta.getStatusCode()).isEqualTo(200);
        assertThat(resposta.getHeaders()).containsEntry("Content-Type", "application/json");
        assertThat(tokens.valido(corpo.get("token").asText())).isTrue();
        assertThat(corpo.get("expiraEm").asText()).isEqualTo("2026-12-15T17:00:00Z");
    }

    @Test
    @DisplayName("deve aceitar o corpo em base64, como o gateway pode entregar")
    void deveAceitarCorpoEmBase64() {
        APIGatewayV2HTTPEvent evento = evento(corpo(CPF_ATIVO));
        evento.setBody(Base64.getEncoder().encodeToString(evento.getBody().getBytes(StandardCharsets.UTF_8)));
        evento.setIsBase64Encoded(true);

        assertThat(handler(clientes).handleRequest(evento, null).getStatusCode()).isEqualTo(200);
    }

    @Test
    @DisplayName("deve devolver 400 com DOCUMENTO_INVALIDO para CPF invalido")
    void deveRecusarCpfInvalido() throws Exception {
        APIGatewayV2HTTPResponse resposta = chamar(handler(clientes), corpo("111"));

        assertThat(resposta.getStatusCode()).isEqualTo(400);
        assertThat(JSON.readTree(resposta.getBody()).get("codigo").asText()).isEqualTo("DOCUMENTO_INVALIDO");
    }

    @ParameterizedTest
    @ValueSource(strings = {"nao e json", "{}", "{\"documento\":10433218100}", "{\"cpf\":\"10433218100\"}"})
    @DisplayName("deve devolver 400 para corpo que nao e JSON ou nao traz o documento como texto")
    void deveRecusarCorpoInvalido(String corpo) {
        assertThat(chamar(handler(clientes), corpo).getStatusCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("deve devolver 400 para requisicao sem corpo")
    void deveRecusarRequisicaoSemCorpo() {
        assertThat(chamar(handler(clientes), null).getStatusCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("deve devolver 401 com CLIENTE_NAO_CADASTRADO para documento valido sem cadastro")
    void deveRecusarClienteNaoCadastrado() throws Exception {
        APIGatewayV2HTTPResponse resposta = chamar(handler(clientes), corpo(CPF_NAO_CADASTRADO));

        assertThat(resposta.getStatusCode()).isEqualTo(401);
        assertThat(JSON.readTree(resposta.getBody()).get("codigo").asText()).isEqualTo("CLIENTE_NAO_CADASTRADO");
    }

    @Test
    @DisplayName("deve devolver 403 com CLIENTE_INATIVO para o cliente inativo, inclusive com CNPJ")
    void deveRecusarClienteInativo() throws Exception {
        APIGatewayV2HTTPResponse resposta = chamar(handler(clientes), corpo(CNPJ_INATIVO));

        assertThat(resposta.getStatusCode()).isEqualTo(403);
        assertThat(JSON.readTree(resposta.getBody()).get("codigo").asText()).isEqualTo("CLIENTE_INATIVO");
    }

    @Test
    @DisplayName("deve devolver 500 sem detalhe quando o banco falha, e registrar a classe da falha")
    void deveDevolverErroInternoQuandoOBancoFalha() throws Exception {
        ClienteGateway bancoFora = documento -> {
            throw new ConsultaDeClienteException(new java.sql.SQLException("conexao recusada"));
        };

        APIGatewayV2HTTPResponse resposta = chamar(handler(bancoFora), corpo(CPF_ATIVO));

        assertThat(resposta.getStatusCode()).isEqualTo(500);
        assertThat(JSON.readTree(resposta.getBody()).get("codigo").asText()).isEqualTo("ERRO_INTERNO");
        assertThat(resposta.getBody()).doesNotContain("conexao recusada");
        assertThat(linhaDoLog().get("resultado").asText()).isEqualTo("erro: ConsultaDeClienteException");
    }

    @Test
    @DisplayName("deve registrar o id da requisicao do gateway e nunca o documento inteiro")
    void deveRegistrarIdDoGatewayEDocumentoMascarado() throws Exception {
        chamar(handler(clientes), corpo(CPF_ATIVO));

        JsonNode linha = linhaDoLog();
        assertThat(linha.get("requisicao_id").asText()).isEqualTo("ID-DO-GATEWAY-1=");
        assertThat(linha.get("evento").asText()).isEqualTo("autenticacao");
        assertThat(linha.get("documento").asText()).isEqualTo("*********00");
        assertThat(log.toString(StandardCharsets.UTF_8)).doesNotContain(CPF_ATIVO);
    }

    private AutenticarClienteHandler handler(ClienteGateway gateway) {
        return new AutenticarClienteHandler(
                new AutenticarClienteUseCase(gateway, tokens),
                new RegistroJson(new PrintStream(log, true, StandardCharsets.UTF_8)));
    }

    private static APIGatewayV2HTTPResponse chamar(AutenticarClienteHandler handler, String corpo) {
        return handler.handleRequest(evento(corpo), null);
    }

    private static APIGatewayV2HTTPEvent evento(String corpo) {
        APIGatewayV2HTTPEvent evento = EventLoader.loadApiGatewayHttpEvent("eventos/autenticacao.json");
        evento.setBody(corpo);
        return evento;
    }

    private static String corpo(String documento) {
        return "{\"documento\":\"" + documento + "\"}";
    }

    private JsonNode linhaDoLog() throws Exception {
        return JSON.readTree(log.toString(StandardCharsets.UTF_8).strip());
    }
}
