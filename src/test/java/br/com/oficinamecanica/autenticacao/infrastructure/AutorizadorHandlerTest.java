package br.com.oficinamecanica.autenticacao.infrastructure;

import br.com.oficinamecanica.autenticacao.application.AutorizarRequisicaoUseCase;
import br.com.oficinamecanica.autenticacao.domain.Documento;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2CustomAuthorizerEvent;
import com.amazonaws.services.lambda.runtime.tests.EventLoader;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Autorizador do API Gateway, payload 2.0 com resposta simples")
class AutorizadorHandlerTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String SEGREDO = "segredo-de-teste-da-autenticacao-com-mais-de-trinta-e-dois-bytes";
    private static final Instant AGORA = Instant.parse("2026-12-15T16:00:00Z");
    private static final Duration VALIDADE = Duration.ofMinutes(60);

    private final ByteArrayOutputStream log = new ByteArrayOutputStream();
    private final TokenJwtDeCliente tokens = new TokenJwtDeCliente(() -> SEGREDO, VALIDADE, Clock.fixed(AGORA, ZoneOffset.UTC));
    private final AutorizadorHandler autorizador = new AutorizadorHandler(
            new AutorizarRequisicaoUseCase(tokens), new RegistroJson(new PrintStream(log, true, StandardCharsets.UTF_8)));

    @Test
    @DisplayName("deve responder isAuthorized true para o token do cliente, no formato que o gateway le")
    void deveAutorizarTokenDoCliente() throws Exception {
        Map<String, Boolean> resposta = autorizador.handleRequest(evento("Bearer " + tokenDoCliente()), null);

        assertThat(JSON.writeValueAsString(resposta)).isEqualTo("{\"isAuthorized\":true}");
    }

    @Test
    @DisplayName("deve responder isAuthorized false sem o cabecalho Authorization")
    void deveRecusarSemCabecalho() {
        APIGatewayV2CustomAuthorizerEvent evento = evento("Bearer " + tokenDoCliente());
        evento.setHeaders(new HashMap<>());

        assertThat(autorizador.handleRequest(evento, null)).containsEntry("isAuthorized", false);
    }

    @Test
    @DisplayName("deve responder isAuthorized false para o token de funcionario")
    void deveRecusarTokenDeFuncionario() {
        String deFuncionario = Jwts.builder().issuer("oficina-mecanica-api").subject("admin")
                .claim("perfil", "ADMINISTRADOR").expiration(Date.from(AGORA.plus(VALIDADE)))
                .signWith(Keys.hmacShaKeyFor(SEGREDO.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256).compact();

        assertThat(autorizador.handleRequest(evento("Bearer " + deFuncionario), null)).containsEntry("isAuthorized", false);
    }

    @Test
    @DisplayName("deve responder isAuthorized false para o token expirado")
    void deveRecusarTokenExpirado() {
        TokenJwtDeCliente duasHorasAntes = new TokenJwtDeCliente(
                () -> SEGREDO, VALIDADE, Clock.fixed(AGORA.minus(Duration.ofHours(2)), ZoneOffset.UTC));
        String expirado = duasHorasAntes.emitir(new Documento("10433218100")).valor();

        assertThat(autorizador.handleRequest(evento("Bearer " + expirado), null)).containsEntry("isAuthorized", false);
    }

    @Test
    @DisplayName("deve registrar o id da requisicao do gateway e o resultado")
    void deveRegistrarIdDoGatewayEResultado() throws Exception {
        autorizador.handleRequest(evento("Bearer invalido"), null);

        JsonNode linha = JSON.readTree(log.toString(StandardCharsets.UTF_8).strip());
        assertThat(linha.get("requisicao_id").asText()).isEqualTo("ID-DO-GATEWAY-2=");
        assertThat(linha.get("evento").asText()).isEqualTo("autorizacao");
        assertThat(linha.get("resultado").asText()).isEqualTo("recusado");
    }

    private String tokenDoCliente() {
        return tokens.emitir(new Documento("10433218100")).valor();
    }

    private static APIGatewayV2CustomAuthorizerEvent evento(String cabecalho) {
        APIGatewayV2CustomAuthorizerEvent evento = EventLoader.loadEvent("eventos/autorizacao.json", APIGatewayV2CustomAuthorizerEvent.class);
        Map<String, String> cabecalhos = new HashMap<>(evento.getHeaders());
        cabecalhos.put("authorization", cabecalho);
        evento.setHeaders(cabecalhos);
        return evento;
    }
}
