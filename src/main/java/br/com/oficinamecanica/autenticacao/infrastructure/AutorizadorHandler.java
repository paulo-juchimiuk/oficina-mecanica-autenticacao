package br.com.oficinamecanica.autenticacao.infrastructure;

import br.com.oficinamecanica.autenticacao.application.AutorizarRequisicaoUseCase;
import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2CustomAuthorizerEvent;
import java.util.Map;

public class AutorizadorHandler implements RequestHandler<APIGatewayV2CustomAuthorizerEvent, Map<String, Boolean>> {

    private static final String EVENTO = "autorizacao";
    private static final String CABECALHO = "authorization";
    private static final String CAMPO_DA_RESPOSTA = "isAuthorized";

    private final AutorizarRequisicaoUseCase autorizacao;
    private final RegistroJson registro;

    public AutorizadorHandler() {
        this(Fabrica.autorizarRequisicao(new Ambiente(System.getenv())), new RegistroJson(System.out));
    }

    AutorizadorHandler(AutorizarRequisicaoUseCase autorizacao, RegistroJson registro) {
        this.autorizacao = autorizacao;
        this.registro = registro;
    }

    @Override
    public Map<String, Boolean> handleRequest(APIGatewayV2CustomAuthorizerEvent evento, Context contexto) {
        boolean autorizado = autorizacao.autorizar(cabecalhoDeAutorizacao(evento));
        registro.registrar(requisicaoId(evento, contexto), EVENTO, autorizado ? "autorizado" : "recusado", null);
        return Map.of(CAMPO_DA_RESPOSTA, autorizado);
    }

    private static String cabecalhoDeAutorizacao(APIGatewayV2CustomAuthorizerEvent evento) {
        if (evento.getHeaders() == null) {
            return null;
        }
        return evento.getHeaders().get(CABECALHO);
    }

    private static String requisicaoId(APIGatewayV2CustomAuthorizerEvent evento, Context contexto) {
        if (evento.getRequestContext() == null || evento.getRequestContext().getRequestId() == null) {
            return contexto.getAwsRequestId();
        }
        return evento.getRequestContext().getRequestId();
    }
}
