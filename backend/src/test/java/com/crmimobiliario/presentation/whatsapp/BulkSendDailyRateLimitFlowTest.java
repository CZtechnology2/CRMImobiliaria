package com.crmimobiliario.presentation.whatsapp;

import com.crmimobiliario.integrations.whatsapp.WppConnectApiClient;
import com.crmimobiliario.integrations.whatsapp.WppConnectInstanceResult;
import com.crmimobiliario.integrations.whatsapp.WppConnectSendResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Cobre o teto diário de WHATSAPP_BULK_SEND por tenant — aqui é um teto de
 * VOLUME (soma de destinatários), não de quantidade de chamadas: uma única
 * campanha com mais destinatários do que a cota diária configurada já deve
 * ser recusada de uma vez, sem criar a campanha nem enfileirar nenhum envio.
 * Diferente dos outros testes de rate limit (bloqueados no
 * {@code RateLimitFilter}, antes do DispatcherServlet), este caminho passa
 * pelo {@code GlobalExceptionHandler} (ver {@code RateLimitExceededException}
 * lançada em {@code WhatsAppBulkCampaignService}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "app.rate-limit.enabled=true",
                "app.rate-limit.whatsapp-bulk-send.max-recipients-per-day=2"
        })
class BulkSendDailyRateLimitFlowTest {

    @LocalServerPort
    private int port;

    @MockitoBean
    private WppConnectApiClient wppConnectApiClient;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        Mockito.reset(wppConnectApiClient);
        when(wppConnectApiClient.createInstance(any(), any(), any())).thenReturn(new WppConnectInstanceResult("CONNECTING", "base64qrdata", null, "wpp-token"));
        when(wppConnectApiClient.sendTextMessage(any(), any(), any())).thenReturn(new WppConnectSendResult("wpp-msg-id", "success"));

        // Ver comentário em LoginRateLimitFlowTest: Redis é compartilhado
        // entre classes de teste, precisa ser limpo para não herdar cota já
        // consumida por outra classe (ex.: register-tenant-ip).
        Set<String> keys = redisTemplate.keys("ratelimit:*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    @Test
    void campanhaComMaisDestinatariosQueACotaDiariaERecusadaComRetryAfterENaoChegaAEnviarNada() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Bulk Cota " + suffix, "admin.bulkcota." + suffix + "@example.com");
        String instanceId = createInstance(token, "Instância " + suffix);

        // Cota configurada para 2/dia; 3 leads num único disparo já excede.
        String lead1 = createLead(token, "Lead Cota A " + suffix, "5511930000001");
        String lead2 = createLead(token, "Lead Cota B " + suffix, "5511930000002");
        String lead3 = createLead(token, "Lead Cota C " + suffix, "5511930000003");

        HttpResponse<String> campaignResponse = post("/api/v1/whatsapp/bulk-campaigns", token, Map.of(
                "instanceId", instanceId,
                "name", "Campanha acima da cota " + suffix,
                "messageContent", "Olá, temos novidades!",
                "leadIds", List.of(lead1, lead2, lead3)));

        assertThat(campaignResponse.statusCode()).isEqualTo(429);
        assertThat(campaignResponse.headers().firstValue("Retry-After")).isPresent();

        JsonNode campaigns = objectMapper.readTree(get("/api/v1/whatsapp/bulk-campaigns", token).body());
        assertThat(campaigns).isEmpty();

        // Nada foi enviado de verdade — a checagem de cota acontece antes de
        // qualquer publicação na fila de envio (createInstance() já foi
        // chamado no setup acima, legitimamente; é sendTextMessage() que não
        // pode ter sido acionado).
        Mockito.verify(wppConnectApiClient, Mockito.never()).sendTextMessage(any(), any(), any());
    }

    private String createInstance(String token, String name) throws Exception {
        HttpResponse<String> response = post("/api/v1/whatsapp/instances", token, Map.of("name", name));
        assertThat(response.statusCode()).isEqualTo(201);
        return objectMapper.readTree(response.body()).get("id").asText();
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

    private String createLead(String token, String name, String phone) throws Exception {
        HttpResponse<String> response = post("/api/v1/leads", token, Map.of("name", name, "source", "SITE", "phone", phone));
        assertThat(response.statusCode()).isEqualTo(201);
        return objectMapper.readTree(response.body()).get("id").asText();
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
