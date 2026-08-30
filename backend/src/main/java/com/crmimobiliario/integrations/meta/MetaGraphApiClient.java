package com.crmimobiliario.integrations.meta;

import com.crmimobiliario.shared.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

import java.util.Map;

/**
 * Cliente REST para a Meta Graph API — envio de mensagens (Messenger Send API,
 * que também atende Instagram DMs no mesmo endpoint) e validação de um Page
 * Access Token no momento de conectar uma instância. Mesmo padrão do
 * {@code WppConnectApiClient}: RestClient + JsonNode com fallback nulo,
 * {@link RestClientException} sempre convertida em {@link BusinessException}.
 *
 * Diferente do WPPConnect, o token vai como query param
 * {@code access_token} (é assim que a própria Meta documenta a Send API), não
 * no path nem em header.
 */
@Component
public class MetaGraphApiClient {

    private final RestClient restClient;

    public MetaGraphApiClient(@Value("${app.meta.graph-api-base-url}") String baseUrl) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    /**
     * Confirma que o Page Access Token informado no formulário de conexão é
     * válido, chamando {@code GET /me}. Não valida se o token tem as
     * permissões de mensageria (isso só se descobre no primeiro envio real) —
     * é só uma checagem de "o token existe e não expirou" antes de salvar a
     * instância.
     */
    public String verifyAccessToken(String pageAccessToken) {
        JsonNode response = get("/me", pageAccessToken);
        String id = textOrNull(response, "id");
        if (id == null) {
            throw new BusinessException("Token de acesso da Meta inválido ou expirado");
        }
        return id;
    }

    public MetaSendResult sendTextMessage(String pageAccessToken, String recipientId, String text) {
        Map<String, Object> body = Map.of(
                "recipient", Map.of("id", recipientId),
                "message", Map.of("text", text),
                "messaging_type", "RESPONSE");
        JsonNode response = post("/me/messages", pageAccessToken, body);
        return new MetaSendResult(textOrNull(response, "message_id"));
    }

    private JsonNode get(String path, String accessToken) {
        try {
            return restClient.get()
                    .uri(uriBuilder -> uriBuilder.path(path).queryParam("access_token", accessToken).build())
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException ex) {
            throw new BusinessException("Falha ao comunicar com a Meta Graph API: " + ex.getMessage());
        }
    }

    private JsonNode post(String path, String accessToken, Map<String, Object> body) {
        try {
            return restClient.post()
                    .uri(uriBuilder -> uriBuilder.path(path).queryParam("access_token", accessToken).build())
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException ex) {
            throw new BusinessException("Falha ao comunicar com a Meta Graph API: " + ex.getMessage());
        }
    }

    private String textOrNull(JsonNode node, String field) {
        if (node == null) {
            return null;
        }
        JsonNode value = node.get(field);
        return value != null && !value.isMissingNode() && !value.isNull() ? value.asString() : null;
    }
}
