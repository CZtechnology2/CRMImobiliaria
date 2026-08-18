package com.crmimobiliario.integrations.whatsapp;

import com.crmimobiliario.shared.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

import java.net.http.HttpClient;
import java.util.Map;

/**
 * Cliente REST para o WPPConnect Server (gateway self-hosted que fala com o
 * WhatsApp via WhatsApp Web multi-device) — substituiu a Evolution API nesta
 * fase por instabilidade recorrente do serviço anterior.
 *
 * Autenticação: diferente do que a documentação pública sugere (um header
 * {@code Authorization: Bearer}), lendo o middleware de auth real do
 * wppconnect-server ({@code src/middleware/auth.ts}), o token não vai em
 * header nenhum — ele SUBSTITUI o nome da sessão no segmento de URL, no
 * formato {@code "{sessionName}:{hash}"} (é exatamente o campo {@code full}
 * devolvido por {@code generate-token}, já com os caracteres do hash trocados
 * para serem seguros em URL). Um header Authorization era comparado sem o
 * nome da sessão embutido, então sempre falhava com 401 — confirmado testando
 * contra uma instância real deste serviço. Por isso {@link #createInstance}
 * guarda o {@code full} inteiro como token (ver
 * {@code WhatsAppInstance#providerToken}) e todo método autenticado depois
 * dele usa só esse token na URL, sem precisar mais do nome da sessão.
 *
 * Também foi preciso forçar HTTP/1.1 explicitamente no cliente: o HttpClient
 * padrão do JDK tenta negociar HTTP/2 mesmo em texto puro, o que o Express
 * (servidor do WPPConnect) não suporta — resultava em erro de I/O
 * ("header parser received no bytes") em toda chamada.
 *
 * Como na Evolution, a leitura das respostas é feita via {@link JsonNode} com
 * fallback nulo em vez de DTOs rígidos — os nomes de campo abaixo foram
 * confirmados lendo o código-fonte do wppconnect-server (não há especificação
 * OpenAPI publicada e confiável no momento em que isso foi escrito), mas o
 * payload de mensagem recebida via webhook não pôde ser validado contra uma
 * instância pareada de verdade (isso exige escanear o QR Code com um
 * celular). Revise
 * {@link com.crmimobiliario.application.whatsapp.WhatsAppWebhookService}
 * após o primeiro pareamento real.
 */
@Component
@Slf4j
public class WppConnectApiClient {

    private final RestClient restClient;
    private final String secretKey;

    public WppConnectApiClient(
            @Value("${app.whatsapp.wppconnect.base-url}") String baseUrl,
            @Value("${app.whatsapp.wppconnect.secret-key}") String secretKey) {
        HttpClient httpClient = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(new JdkClientHttpRequestFactory(httpClient))
                .build();
        this.secretKey = secretKey;
    }

    public WppConnectInstanceResult createInstance(String sessionName, String webhookUrl, String pairingPhoneNumber) {
        String token = generateToken(sessionName);
        return startSession(token, webhookUrl, pairingPhoneNumber);
    }

    public WppConnectInstanceResult refreshQrCode(String token, String webhookUrl, String pairingPhoneNumber) {
        return startSession(token, webhookUrl, pairingPhoneNumber);
    }

    public String getConnectionState(String token) {
        JsonNode response = get("/api/" + token + "/check-connection-session");
        boolean connected = response != null && response.get("status") != null && response.get("status").asBoolean(false);
        return connected ? "CONNECTED" : "DISCONNECTED";
    }

    public void deleteInstance(String token) {
        try {
            restClient.post()
                    .uri("/api/" + token + "/close-session")
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException ex) {
            log.warn("Falha ao encerrar sessão no WPPConnect (prosseguindo mesmo assim)", ex);
        }
    }

    public WppConnectSendResult sendTextMessage(String token, String phone, String text) {
        Map<String, Object> body = Map.of("phone", phone, "message", text);
        JsonNode response = post("/api/" + token + "/send-message", body);
        JsonNode first = firstResponseItem(response);
        String messageId = textOrNull(first, "id");
        if (messageId == null) {
            messageId = textOrNull(first, "id", "id");
        }
        return new WppConnectSendResult(messageId, textOrNull(response, "status"));
    }

    private JsonNode firstResponseItem(JsonNode response) {
        if (response == null) {
            return null;
        }
        JsonNode items = response.get("response");
        return items != null && items.isArray() && !items.isEmpty() ? items.get(0) : null;
    }

    private String generateToken(String sessionName) {
        JsonNode response = post("/api/" + sessionName + "/" + secretKey + "/generate-token", Map.of());
        String full = textOrNull(response, "full");
        if (full == null) {
            throw new BusinessException("WPPConnect não retornou um token de sessão válido");
        }
        return full;
    }

    private WppConnectInstanceResult startSession(String token, String webhookUrl, String pairingPhoneNumber) {
        Map<String, Object> body = pairingPhoneNumber == null || pairingPhoneNumber.isBlank()
                ? Map.of("webhook", webhookUrl, "waitQrCode", true)
                : Map.of("webhook", webhookUrl, "waitQrCode", true, "phone", pairingPhoneNumber);
        JsonNode response = post("/api/" + token + "/start-session", body);
        return new WppConnectInstanceResult(
                textOrNull(response, "status"),
                asDataUri(textOrNull(response, "qrcode")),
                textOrNull(response, "phoneCode"),
                token);
    }

    /**
     * O wppconnect-server é inconsistente: numa sessão nova devolve o base64
     * puro do PNG, mas ao reabrir uma sessão já existente devolve com o
     * prefixo {@code data:image/png;base64,} — sem normalizar aqui, a tag
     * {@code <img>} do frontend não renderiza nada no primeiro pareamento
     * (confirmado comparando as duas respostas reais do serviço).
     */
    private String asDataUri(String qrCode) {
        if (qrCode == null || qrCode.startsWith("data:")) {
            return qrCode;
        }
        return "data:image/png;base64," + qrCode;
    }

    private JsonNode post(String path, Map<String, Object> body) {
        try {
            return restClient.post()
                    .uri(path)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException ex) {
            throw new BusinessException("Falha ao comunicar com o WPPConnect: " + ex.getMessage());
        }
    }

    private JsonNode get(String path) {
        try {
            return restClient.get()
                    .uri(path)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException ex) {
            throw new BusinessException("Falha ao comunicar com o WPPConnect: " + ex.getMessage());
        }
    }

    private String textOrNull(JsonNode node, String... path) {
        if (node == null) {
            return null;
        }
        JsonNode current = node;
        for (String segment : path) {
            if (current == null || current.isMissingNode() || current.isNull()) {
                return null;
            }
            current = current.get(segment);
        }
        return current != null && !current.isMissingNode() && !current.isNull() ? current.asString() : null;
    }
}
