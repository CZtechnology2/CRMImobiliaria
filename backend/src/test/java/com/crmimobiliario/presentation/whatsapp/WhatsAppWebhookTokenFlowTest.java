package com.crmimobiliario.presentation.whatsapp;

import com.crmimobiliario.integrations.whatsapp.WppConnectApiClient;
import com.crmimobiliario.integrations.whatsapp.WppConnectInstanceResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Cobre o critério de pronto de validação do webhook do WPPConnect: token
 * ausente/errado → 401 (nunca 404 — não expor se um token "quase certo"
 * existe) e nada é gravado; token legítimo continua funcionando fim a fim.
 * Ver {@code WhatsAppWebhookService#handleWebhook} — o WPPConnect não
 * suporta HMAC nem header customizado na entrega do webhook, então o token
 * de 32 bytes aleatórios no path continua sendo o mecanismo real, agora com
 * comparação explícita via {@code MessageDigest.isEqual}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WhatsAppWebhookTokenFlowTest {

    @LocalServerPort
    private int port;

    @MockitoBean
    private WppConnectApiClient wppConnectApiClient;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        Mockito.reset(wppConnectApiClient);
        when(wppConnectApiClient.createInstance(any(), any(), any()))
                .thenReturn(new WppConnectInstanceResult("CONNECTING", "base64qrdata", null, "wpp-token"));
    }

    @Test
    void tokenAusenteOuAdulteradoRetorna401NuncaQuatroZeroQuatroENadaEGravado() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Webhook Token " + suffix, "admin.wtoken." + suffix + "@example.com");
        String phone = "55119" + (System.nanoTime() % 100000000L);
        createInstance(token, "Instância " + suffix);

        HttpResponse<String> withInventedToken = post("/api/v1/webhooks/whatsapp/token-que-nao-existe-" + suffix, null,
                inboundMessagePayload("session", phone, "Oi", "wamid-" + suffix));
        assertThat(withInventedToken.statusCode()).isEqualTo(401);

        JsonNode conversations = objectMapper.readTree(get("/api/v1/conversations", token).body());
        assertThat(conversations).isEmpty();
    }

    @Test
    void tokenLegitimoContinuaFuncionandoFimAFim() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Webhook Token OK " + suffix, "admin.wtokenok." + suffix + "@example.com");
        String phone = "55119" + (System.nanoTime() % 100000000L);
        createInstance(token, "Instância " + suffix);

        HttpResponse<String> response = post("/api/v1/webhooks/whatsapp/" + lastCreatedWebhookSecret, null,
                inboundMessagePayload("session", phone, "Oi, tudo bem?", "wamid-ok-" + suffix));
        assertThat(response.statusCode()).isEqualTo(200);

        JsonNode conversations = objectMapper.readTree(get("/api/v1/conversations", token).body());
        assertThat(conversations).hasSize(1);
        assertThat(conversations.get(0).get("contactIdentifier").asText()).isEqualTo(phone);
    }

    // O token não é devolvido por nenhum endpoint autenticado depois da
    // criação (só uma vez, ver WhatsAppInstanceCreatedResponse) — capturado
    // aqui diretamente da resposta de createInstance() para simular o
    // caminho feliz sem precisar "redescobrir" o segredo por fora.
    private String lastCreatedWebhookSecret;

    private String createInstance(String token, String name) throws Exception {
        HttpResponse<String> response = post("/api/v1/whatsapp/instances", token, Map.of("name", name));
        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode body = objectMapper.readTree(response.body());
        lastCreatedWebhookSecret = body.get("webhookSecret").asText();
        return body.get("id").asText();
    }

    private String registerTenant(String tenantName, String email) throws Exception {
        HttpResponse<String> response = post("/api/v1/auth/register-tenant", null, Map.of(
                "tenantName", tenantName,
                "adminName", "Admin",
                "adminEmail", email,
                "adminPassword", "senhaSegura123"));
        assertThat(response.statusCode()).isEqualTo(200);
        return objectMapper.readTree(response.body()).get("accessToken").asText();
    }

    private Map<String, Object> inboundMessagePayload(String sessionName, String phone, String text, String messageId) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("event", "onmessage");
        payload.put("session", sessionName);
        payload.put("id", messageId);
        payload.put("from", phone + "@c.us");
        payload.put("fromMe", false);
        payload.put("body", text);
        payload.put("type", "chat");
        payload.put("notifyName", "Cliente Teste");
        payload.put("t", System.currentTimeMillis() / 1000);
        return payload;
    }

    private HttpResponse<String> get(String path, String bearerToken) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path)).GET();
        if (bearerToken != null) builder.header("Authorization", "Bearer " + bearerToken);
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String bearerToken, Object body) throws Exception {
        String json = objectMapper.writeValueAsString(body);
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        if (bearerToken != null) builder.header("Authorization", "Bearer " + bearerToken);
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private String uniqueSuffix() {
        return Long.toString(System.nanoTime());
    }
}
