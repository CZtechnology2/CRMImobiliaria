package com.crmimobiliario.presentation.meta;

import com.crmimobiliario.integrations.meta.MetaGraphApiClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Cobre o critério de pronto da validação de assinatura do webhook da Meta:
 * ausente/adulterada → 401 e nada é gravado; legítima continua funcionando
 * fim a fim (cria a mensagem/conversa de verdade). App Secret fixo via
 * propriedade só para este teste poder calcular a assinatura esperada.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.meta.app-secret=teste-app-secret-fixo")
class MetaWebhookSignatureFlowTest {

    private static final String APP_SECRET = "teste-app-secret-fixo";

    @LocalServerPort
    private int port;

    @MockitoBean
    private MetaGraphApiClient metaGraphApiClient;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        Mockito.reset(metaGraphApiClient);
        when(metaGraphApiClient.verifyAccessToken(any())).thenReturn("Página de Teste");
    }

    @Test
    void assinaturaAusenteOuAdulteradaRetorna401ENadaEGravado() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Meta Sig " + suffix, "admin.metasig." + suffix + "@example.com");
        String pageId = pageIdOf(suffix);
        connectMessengerInstance(token, "Página " + suffix, pageId);

        String rawBody = messagingEventPayload(pageId, "psid-" + suffix, "Olá, tudo bem?");

        HttpResponse<String> withoutSignature = postWebhook(rawBody, null);
        assertThat(withoutSignature.statusCode()).isEqualTo(401);

        HttpResponse<String> withTamperedSignature = postWebhook(rawBody, "sha256=" + "0".repeat(64));
        assertThat(withTamperedSignature.statusCode()).isEqualTo(401);

        HttpResponse<String> withWrongSecret = postWebhook(rawBody, hmacSha256Header(rawBody, "chave-errada"));
        assertThat(withWrongSecret.statusCode()).isEqualTo(401);

        // Nada foi persistido em nenhuma das três tentativas.
        JsonNode conversations = objectMapper.readTree(get("/api/v1/conversations", token).body());
        assertThat(conversations).isEmpty();
    }

    @Test
    void assinaturaLegitimaContinuaFuncionandoFimAFim() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Meta Sig OK " + suffix, "admin.metasigok." + suffix + "@example.com");
        String pageId = pageIdOf(suffix);
        connectMessengerInstance(token, "Página OK " + suffix, pageId);

        String rawBody = messagingEventPayload(pageId, "psid-ok-" + suffix, "Quero saber mais sobre o apartamento");

        HttpResponse<String> response = postWebhook(rawBody, hmacSha256Header(rawBody, APP_SECRET));
        assertThat(response.statusCode()).isEqualTo(200);

        JsonNode conversations = objectMapper.readTree(get("/api/v1/conversations", token).body());
        assertThat(conversations).hasSize(1);
        assertThat(conversations.get(0).get("contactIdentifier").asText()).isEqualTo("psid-ok-" + suffix);
    }

    /**
     * Page ID só numérico (como os reais da Meta), limitado a 15 dígitos —
     * {@code channel_instances.external_account_id} é {@code varchar(20)}
     * (dimensionado originalmente para telefone; achado durante este teste,
     * fora do escopo desta tarefa de validação de assinatura, mas registrado
     * no resumo final).
     */
    private String pageIdOf(String suffix) {
        return String.valueOf(Long.parseLong(suffix) % 1_000_000_000_000_000L);
    }

    private String messagingEventPayload(String pageId, String senderId, String text) throws Exception {
        Map<String, Object> payload = Map.of(
                "object", "page",
                "entry", java.util.List.of(Map.of(
                        "id", pageId,
                        "messaging", java.util.List.of(Map.of(
                                "sender", Map.of("id", senderId),
                                "message", Map.of("mid", "mid-1", "text", text))))));
        return objectMapper.writeValueAsString(payload);
    }

    private String hmacSha256Header(String rawBody, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] computed = mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8));
        return "sha256=" + HexFormat.of().formatHex(computed);
    }

    private void connectMessengerInstance(String token, String name, String pageId) throws Exception {
        HttpResponse<String> response = post("/api/v1/meta/instances", token, Map.of(
                "name", name,
                "channel", "MESSENGER",
                "pageId", pageId,
                "pageAccessToken", "fake-page-token"));
        assertThat(response.statusCode()).isEqualTo(201);
    }

    private HttpResponse<String> postWebhook(String rawBody, String signatureHeader) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + "/api/v1/webhooks/meta"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(rawBody));
        if (signatureHeader != null) {
            builder.header("X-Hub-Signature-256", signatureHeader);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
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
