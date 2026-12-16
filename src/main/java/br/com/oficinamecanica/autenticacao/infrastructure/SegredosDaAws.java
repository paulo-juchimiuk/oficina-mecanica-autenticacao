package br.com.oficinamecanica.autenticacao.infrastructure;

import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

class SegredosDaAws {

    private final Map<String, String> lidos = new ConcurrentHashMap<>();
    private volatile SecretsManagerClient cliente;

    String valor(String arn) {
        return lidos.computeIfAbsent(arn, this::ler);
    }

    private String ler(String arn) {
        return cliente().getSecretValue(pedido -> pedido.secretId(arn)).secretString();
    }

    private SecretsManagerClient cliente() {
        if (cliente == null) {
            cliente = SecretsManagerClient.builder().httpClient(UrlConnectionHttpClient.create()).build();
        }
        return cliente;
    }
}
