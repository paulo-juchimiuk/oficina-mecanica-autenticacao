package br.com.oficinamecanica.autenticacao.infrastructure;

import br.com.oficinamecanica.autenticacao.application.AutenticarClienteUseCase;
import br.com.oficinamecanica.autenticacao.application.ClienteInativoException;
import br.com.oficinamecanica.autenticacao.application.ClienteNaoCadastradoException;
import br.com.oficinamecanica.autenticacao.application.TokenDeCliente;
import br.com.oficinamecanica.autenticacao.domain.DocumentoInvalidoException;
import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

public class AutenticarClienteHandler implements RequestHandler<APIGatewayV2HTTPEvent, APIGatewayV2HTTPResponse> {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String EVENTO = "autenticacao";
    private static final String CAMPO_DOCUMENTO = "documento";
    private static final Map<String, String> CABECALHOS = Map.of("Content-Type", "application/json");
    private static final int OK = 200;
    private static final int REQUISICAO_INVALIDA = 400;
    private static final int NAO_AUTORIZADO = 401;
    private static final int PROIBIDO = 403;
    private static final int ERRO_INTERNO = 500;

    private final AutenticarClienteUseCase autenticacao;
    private final RegistroJson registro;

    public AutenticarClienteHandler() {
        this(Fabrica.autenticarCliente(new Ambiente(System.getenv())), new RegistroJson(System.out));
    }

    AutenticarClienteHandler(AutenticarClienteUseCase autenticacao, RegistroJson registro) {
        this.autenticacao = autenticacao;
        this.registro = registro;
    }

    @Override
    public APIGatewayV2HTTPResponse handleRequest(APIGatewayV2HTTPEvent evento, Context contexto) {
        String requisicaoId = requisicaoId(evento, contexto);
        String documento = null;
        try {
            documento = documentoDoCorpo(evento);
            TokenDeCliente token = autenticacao.autenticar(documento);
            registro.registrar(requisicaoId, EVENTO, "autenticado", documento);
            return resposta(OK, Map.of("token", token.valor(), "expiraEm", token.expiraEm().toString()));
        } catch (CorpoInvalidoException | DocumentoInvalidoException invalido) {
            return erro(requisicaoId, documento, REQUISICAO_INVALIDA, "DOCUMENTO_INVALIDO", invalido.getMessage());
        } catch (ClienteNaoCadastradoException naoCadastrado) {
            return erro(requisicaoId, documento, NAO_AUTORIZADO, "CLIENTE_NAO_CADASTRADO", naoCadastrado.getMessage());
        } catch (ClienteInativoException inativo) {
            return erro(requisicaoId, documento, PROIBIDO, "CLIENTE_INATIVO", inativo.getMessage());
        } catch (RuntimeException falha) {
            registro.registrar(requisicaoId, EVENTO, "erro: " + falha.getClass().getSimpleName(), documento);
            return resposta(ERRO_INTERNO, Map.of("codigo", "ERRO_INTERNO", "mensagem", "Nao foi possivel autenticar agora"));
        }
    }

    private APIGatewayV2HTTPResponse erro(String requisicaoId, String documento, int status, String codigo, String mensagem) {
        registro.registrar(requisicaoId, EVENTO, codigo.toLowerCase(), documento);
        return resposta(status, Map.of("codigo", codigo, "mensagem", mensagem));
    }

    private static String requisicaoId(APIGatewayV2HTTPEvent evento, Context contexto) {
        if (evento.getRequestContext() == null || evento.getRequestContext().getRequestId() == null) {
            return contexto.getAwsRequestId();
        }
        return evento.getRequestContext().getRequestId();
    }

    private static String documentoDoCorpo(APIGatewayV2HTTPEvent evento) {
        String corpo = evento.getBody();
        if (corpo == null) {
            throw new CorpoInvalidoException();
        }
        if (evento.getIsBase64Encoded()) {
            corpo = new String(Base64.getDecoder().decode(corpo), StandardCharsets.UTF_8);
        }
        try {
            JsonNode documento = JSON.readTree(corpo).get(CAMPO_DOCUMENTO);
            if (documento == null || !documento.isTextual()) {
                throw new CorpoInvalidoException();
            }
            return documento.asText();
        } catch (JsonProcessingException corpoQueNaoEJson) {
            throw new CorpoInvalidoException();
        }
    }

    private static APIGatewayV2HTTPResponse resposta(int status, Map<String, String> campos) {
        try {
            return APIGatewayV2HTTPResponse.builder()
                    .withStatusCode(status)
                    .withHeaders(CABECALHOS)
                    .withBody(JSON.writeValueAsString(new LinkedHashMap<>(campos)))
                    .build();
        } catch (JsonProcessingException falha) {
            throw new IllegalStateException(falha);
        }
    }
}
