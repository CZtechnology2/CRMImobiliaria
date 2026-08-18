package com.crmimobiliario.presentation.ai;

import com.crmimobiliario.domain.whatsapp.WhatsAppInstance;
import com.crmimobiliario.infrastructure.persistence.WhatsAppInstanceJpaRepository;
import com.crmimobiliario.integrations.ai.AiClient;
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
 * Cobre o critério de "pronto" da Fase 9: lead novo recebe score e sugestão
 * de corretor/imóveis automaticamente, resumo diário é gerado. Cobre também
 * o restante do escopo (análise de sentimento/urgência com criação
 * automática de tarefa, geração de mensagem, resumo de conversa). A OpenAI
 * real é substituída por um mock — não há como testar contra a API de
 * verdade sem consumir uma chave/orçamento real do usuário.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AiFlowTest {

    @LocalServerPort
    private int port;

    @MockitoBean
    private AiClient aiClient;

    @MockitoBean
    private WppConnectApiClient wppConnectApiClient;

    @Autowired
    private WhatsAppInstanceJpaRepository whatsAppInstanceJpaRepository;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final tools.jackson.databind.ObjectMapper toolsObjectMapper = new tools.jackson.databind.ObjectMapper();

    @BeforeEach
    void setUp() {
        Mockito.reset(aiClient, wppConnectApiClient);
        when(wppConnectApiClient.createInstance(any(), any(), any())).thenReturn(new WppConnectInstanceResult("CONNECTING", "base64qrdata", null, "wpp-token"));
        when(wppConnectApiClient.sendTextMessage(any(), any(), any())).thenReturn(new WppConnectSendResult("wpp-msg-id", "success"));
    }

    @Test
    void leadNovoRecebeScoreSugestaoDeCorretorEImoveisAutomaticamente() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária IA " + suffix, "admin.ia." + suffix + "@example.com");

        String agentId = createAgent(token, "agente.ia." + suffix + "@example.com");
        String propertyId = createProperty(token, "Apto IA " + suffix, "São Paulo", 300000);

        tools.jackson.databind.JsonNode insight = toolsObjectMapper.readTree("""
                {
                  "score": 85,
                  "sellChancePercent": 70,
                  "scoreReasoning": "Lead qualificado, informou telefone e faixa de preço compatível",
                  "suggestedAgentId": "%s",
                  "agentReasoning": "Corretor com melhor taxa de conversão",
                  "suggestedPropertyIds": ["%s"],
                  "propertyReasoning": "Único imóvel disponível na cidade e faixa de preço do lead"
                }
                """.formatted(agentId, propertyId));
        when(aiClient.completeJson(any(), any())).thenReturn(insight);

        Map<String, Object> leadBody = new HashMap<>();
        leadBody.put("name", "Lead IA " + suffix);
        leadBody.put("source", "SITE");
        leadBody.put("phone", "5511988887777");
        leadBody.put("city", "São Paulo");
        leadBody.put("propertyTypeInterest", "APARTMENT");
        leadBody.put("priceRangeMin", 250000);
        leadBody.put("priceRangeMax", 320000);
        HttpResponse<String> createResponse = post("/api/v1/leads", token, leadBody);
        assertThat(createResponse.statusCode()).isEqualTo(201);
        String leadId = objectMapper.readTree(createResponse.body()).get("id").asText();

        JsonNode lead = waitForLeadScored(leadId, token);
        assertThat(lead.get("score").asInt()).isEqualTo(85);
        assertThat(lead.get("aiSellChancePercent").asInt()).isEqualTo(70);
        assertThat(lead.get("aiScoreReasoning").asText()).contains("qualificado");
        assertThat(lead.get("aiSuggestedAgent").get("id").asText()).isEqualTo(agentId);

        JsonNode detail = objectMapper.readTree(get("/api/v1/leads/" + leadId, token).body());
        assertThat(detail.get("aiSuggestedProperties")).hasSize(1);
        assertThat(detail.get("aiSuggestedProperties").get(0).get("id").asText()).isEqualTo(propertyId);

        JsonNode activities = objectMapper.readTree(get("/api/v1/leads/" + leadId, token).body()).get("activities");
        boolean hasAiAnalyzedActivity = false;
        for (JsonNode activity : activities) {
            if ("AI_ANALYZED".equals(activity.get("type").asText())) hasAiAnalyzedActivity = true;
        }
        assertThat(hasAiAnalyzedActivity).isTrue();
    }

    @Test
    void mensagemUrgenteDetectadaPelaIaCriaTarefaAutomaticamente() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária IA Urg " + suffix, "admin.iaurg." + suffix + "@example.com");
        String phone = "55119" + (System.nanoTime() % 100000000L);

        String agentId = createAgent(token, "agente.iaurg." + suffix + "@example.com");
        String leadId = createLead(token, "Lead Urgente " + suffix, phone);
        assignLead(token, leadId, agentId);

        tools.jackson.databind.JsonNode urgencyResult = toolsObjectMapper.readTree("""
                {"sentiment": "NEGATIVE", "urgency": "URGENT", "reasoning": "Cliente ameaça desistir da compra hoje"}
                """);
        when(aiClient.completeJson(any(), any())).thenReturn(urgencyResult);

        String instanceId = createInstance(token, "Instância IA " + suffix);
        String webhookToken = webhookTokenFor(instanceId);
        Map<String, Object> payload = inboundMessagePayload(phone, "Se não resolverem hoje eu desisto da compra!", "wamid-urg-" + suffix);
        HttpResponse<String> webhookResponse = post("/api/v1/webhooks/whatsapp/" + webhookToken, null, payload);
        assertThat(webhookResponse.statusCode()).isEqualTo(200);

        JsonNode tasks = waitForTaskCreated(leadId, token);
        assertThat(tasks).hasSize(1);
        assertThat(tasks.get(0).get("assignedTo").get("id").asText()).isEqualTo(agentId);
        assertThat(tasks.get(0).get("title").asText()).contains("urgente");
    }

    @Test
    void corretorGeraMensagemComIa() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária IA Msg " + suffix, "admin.iamsg." + suffix + "@example.com");
        String leadId = createLead(token, "Lead Mensagem " + suffix, "5511900000000");

        when(aiClient.complete(any(), any())).thenReturn(" Olá! Tudo bem? Vi seu interesse em imóveis. ");

        HttpResponse<String> response = post("/api/v1/leads/" + leadId + "/ai/messages/generate", token, Map.of());
        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode body = objectMapper.readTree(response.body());
        assertThat(body.get("message").asText()).isEqualTo("Olá! Tudo bem? Vi seu interesse em imóveis.");
    }

    @Test
    void resumoDeConversaComIaRefleteMensagensTrocadas() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária IA Conv " + suffix, "admin.iaconv." + suffix + "@example.com");
        String phone = "55119" + (System.nanoTime() % 100000000L);

        String instanceId = createInstance(token, "Instância IA Conv " + suffix);
        String webhookToken = webhookTokenFor(instanceId);
        post("/api/v1/webhooks/whatsapp/" + webhookToken, null,
                inboundMessagePayload(phone, "Quero saber mais sobre o apartamento", "wamid-conv-" + suffix));

        JsonNode conversations = objectMapper.readTree(get("/api/v1/whatsapp/conversations", token).body());
        String conversationId = conversations.get(0).get("id").asText();

        when(aiClient.complete(any(), any())).thenReturn("Cliente quer mais detalhes sobre o apartamento; próximo passo: enviar ficha técnica.");

        HttpResponse<String> response = get("/api/v1/whatsapp/conversations/" + conversationId + "/ai/summary", token);
        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode body = objectMapper.readTree(response.body());
        assertThat(body.get("summary").asText()).contains("apartamento");
    }

    @Test
    void resumoDiarioDeIaEGeradoSobDemanda() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária IA Resumo " + suffix, "admin.iaresumo." + suffix + "@example.com");

        when(aiClient.complete(any(), any())).thenReturn("Hoje o CRM teve movimentação normal, sem pontos de atenção.");

        HttpResponse<String> response = get("/api/v1/dashboard/ai/summary?period=DAILY", token);
        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode body = objectMapper.readTree(response.body());
        assertThat(body.get("period").asText()).isEqualTo("DAILY");
        assertThat(body.get("content").asText()).contains("movimentação normal");

        HttpResponse<String> cached = get("/api/v1/dashboard/ai/summary?period=DAILY", token);
        JsonNode cachedBody = objectMapper.readTree(cached.body());
        assertThat(cachedBody.get("content").asText()).isEqualTo(body.get("content").asText());
        // Segunda chamada não deve gerar de novo: o resumo do dia já está persistido (cache).
        Mockito.verify(aiClient, Mockito.times(1)).complete(any(), any());
    }

    private JsonNode waitForLeadScored(String leadId, String token) throws Exception {
        for (int i = 0; i < 50; i++) {
            JsonNode lead = objectMapper.readTree(get("/api/v1/leads/" + leadId, token).body()).get("lead");
            if (!lead.get("score").isNull()) {
                return lead;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("Timeout esperando lead " + leadId + " ser analisado pela IA");
    }

    private JsonNode waitForTaskCreated(String leadId, String token) throws Exception {
        for (int i = 0; i < 50; i++) {
            JsonNode tasks = objectMapper.readTree(get("/api/v1/tasks?leadId=" + leadId, token).body());
            if (tasks.size() > 0) {
                return tasks;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("Timeout esperando tarefa automática para o lead " + leadId);
    }

    private Map<String, Object> inboundMessagePayload(String phone, String text, String messageId) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("event", "onmessage");
        payload.put("session", "test-session");
        payload.put("id", messageId);
        payload.put("from", phone + "@c.us");
        payload.put("fromMe", false);
        payload.put("body", text);
        payload.put("type", "chat");
        payload.put("notifyName", "Cliente Teste");
        payload.put("t", System.currentTimeMillis() / 1000);
        return payload;
    }

    private String webhookTokenFor(String instanceId) {
        WhatsAppInstance instance = whatsAppInstanceJpaRepository.findById(java.util.UUID.fromString(instanceId))
                .orElseThrow(() -> new IllegalStateException("Instância não encontrada no banco: " + instanceId));
        return instance.getWebhookToken();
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

    private String createAgent(String token, String email) throws Exception {
        HttpResponse<String> response = post("/api/v1/users", token, Map.of(
                "name", "Corretor", "email", email, "initialPassword", "senhaSegura123", "role", "AGENT"));
        assertThat(response.statusCode()).isEqualTo(201);
        return objectMapper.readTree(response.body()).get("id").asText();
    }

    private String createLead(String token, String name, String phone) throws Exception {
        HttpResponse<String> response = post("/api/v1/leads", token, Map.of("name", name, "source", "SITE", "phone", phone));
        assertThat(response.statusCode()).isEqualTo(201);
        return objectMapper.readTree(response.body()).get("id").asText();
    }

    private void assignLead(String token, String leadId, String userId) throws Exception {
        HttpResponse<String> response = post("/api/v1/leads/" + leadId + "/assign", token, Map.of("userId", userId));
        assertThat(response.statusCode()).isEqualTo(200);
    }

    private String createProperty(String token, String title, String city, int price) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("title", title);
        body.put("type", "APARTMENT");
        body.put("status", "AVAILABLE");
        body.put("price", price);
        body.put("addressCity", city);
        body.put("bedrooms", 2);
        HttpResponse<String> response = post("/api/v1/properties", token, body);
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
