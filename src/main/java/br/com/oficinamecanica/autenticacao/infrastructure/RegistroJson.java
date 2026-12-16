package br.com.oficinamecanica.autenticacao.infrastructure;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.PrintStream;
import java.util.LinkedHashMap;
import java.util.Map;

class RegistroJson {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int DIGITOS_VISIVEIS = 2;
    private static final String MASCARA = "*";

    private final PrintStream saida;

    RegistroJson(PrintStream saida) {
        this.saida = saida;
    }

    void registrar(String requisicaoId, String evento, String resultado, String documento) {
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put("requisicao_id", requisicaoId);
        campos.put("evento", evento);
        campos.put("resultado", resultado);
        campos.put("documento", mascarar(documento));
        try {
            saida.println(JSON.writeValueAsString(campos));
        } catch (JsonProcessingException falha) {
            saida.println(campos);
        }
    }

    static String mascarar(String documento) {
        if (documento == null || documento.length() <= DIGITOS_VISIVEIS) {
            return MASCARA.repeat(DIGITOS_VISIVEIS);
        }
        int ocultos = documento.length() - DIGITOS_VISIVEIS;
        return MASCARA.repeat(ocultos) + documento.substring(ocultos);
    }
}
