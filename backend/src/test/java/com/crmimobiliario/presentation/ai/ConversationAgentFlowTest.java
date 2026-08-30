package com.crmimobiliario.presentation.ai;

import com.crmimobiliario.domain.conversation.ChannelInstance;
import com.crmimobiliario.infrastructure.persistence.ChannelInstanceJpaRepository;
import com.crmimobiliario.infrastructure.security.TenantContext;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

/**
 * Cobre o núcleo do agente conversacional de IA (WhatsApp): acúmulo de
 * campos extraídos ao longo de vários turnos, handoff por decisão da IA
 * (com distribuição automática), handoff por palavra-chave (sem chamar a
 * IA), assunção manual por um humano interrompendo o agente, regressão da
 * auto-resposta clássica quando a IA está desligada, e persistência de
 * embedding de memória. A OpenAI real é substituída por um mock — os testes
 * distinguem a chamada do agente conversacional das demais chamadas de IA
 * (análise de sentimento, insight de lead) pelo conteúdo do system prompt,
 * já que todas usam o mesmo {@code AiClient.completeJson}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConversationAgentFlowTest {

    @LocalServerPort
    private int port;

    @MockitoBean
    private AiClient aiClient;

    @MockitoBean
    private WppConnectApiClient wppConnectApiClient;

    @Autowired
    private ChannelInstanceJpaRepository whatsAppInstanceJpaRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final tools.jackson.databind.ObjectMapper toolsObjectMapper = new tools.jackson.databind.ObjectMapper();

    @BeforeEach
    void setUp() {
        Mockito.reset(aiClient, wppConnectApiClient);
        when(wppConnectApiClient.createInstance(any(), any(), any())).thenReturn(new WppConnectInstanceResult("CONNECTING", "base64qrdata", null, "wpp-token"));
        when(wppConnectApiClient.sendTextMessage(any(), any(), any())).thenReturn(new WppConnectSendResult("wpp-msg-id", "success"));
        when(aiClient.embed(any())).thenReturn(new float[1536]);
    }

    @Test
    void camposExtraidosSeAcumulamEmMultiplosTurnosSemApagarOQueJaFoiSabido() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Agente Acúmulo " + suffix, "admin.agac." + suffix + "@example.com");
        String phone = "55119" + (System.nanoTime() % 100000000L);
        String instanceId = createInstance(token, "Instância Agente " + suffix);
        enableAiAgent(instanceId, token);

        tools.jackson.databind.JsonNode turn1 = agentTurnResult("Legal! Que tipo de imóvel você procura?", Map.of("city", "Belo Horizonte"), null, 30, false, null);
        tools.jackson.databind.JsonNode turn2 = agentTurnResult("Show, vou verificar apartamentos disponíveis.", Map.of("propertyTypeInterest", "APARTMENT"), null, 45, false, null);
        when(aiClient.completeJson(argThat(this::isAgentSystemPrompt), any())).thenReturn(turn1, turn2);

        sendInbound(instanceId, phone, "Oi, moro em Belo Horizonte", "wamid-t1-" + suffix);
        String leadId = waitForConversationLeadId(phone, token);
        waitForLeadCondition(leadId, token, lead -> lead.get("city") != null && "Belo Horizonte".equals(lead.get("city").asText()));

        sendInbound(instanceId, phone, "Quero um apartamento", "wamid-t2-" + suffix);
        JsonNode finalLead = waitForLeadCondition(leadId, token,
                lead -> lead.get("propertyTypeInterest") != null && "APARTMENT".equals(lead.get("propertyTypeInterest").asText()));

        assertThat(finalLead.get("city").asText()).isEqualTo("Belo Horizonte");
        assertThat(finalLead.get("propertyTypeInterest").asText()).isEqualTo("APARTMENT");
    }

    @Test
    void handoffPorDecisaoDaIaDistribuiParaAgenteElegivel() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Agente Handoff " + suffix, "admin.aghan." + suffix + "@example.com");
        String phone = "55119" + (System.nanoTime() % 100000000L);

        String agentId = createAgent(token, "corretor.aghan." + suffix + "@example.com");
        createDistributionRule(token, "Regra padrão " + suffix);

        String instanceId = createInstance(token, "Instância Agente " + suffix);
        enableAiAgent(instanceId, token);

        tools.jackson.databind.JsonNode handoffResult = agentTurnResult("Perfeito! Vou te transferir para um de nossos especialistas.",
                Map.of(), null, 80, true, "Cliente já informou cidade, tipo e faixa de preço");
        when(aiClient.completeJson(argThat(this::isAgentSystemPrompt), any())).thenReturn(handoffResult);

        sendInbound(instanceId, phone, "Quero um apartamento em BH até 400 mil", "wamid-ho-" + suffix);
        String leadId = waitForConversationLeadId(phone, token);
        JsonNode lead = waitForLeadCondition(leadId, token, l -> l.get("responsible") != null && !l.get("responsible").isNull());

        assertThat(lead.get("responsible").get("id").asText()).isEqualTo(agentId);

        JsonNode conversation = waitForConversationByPhone(phone, token);
        assertThat(conversation.get("handlingMode").asText()).isEqualTo("HUMAN");
        assertThat(conversation.get("handedOffAt").isNull()).isFalse();
    }

    @Test
    void palavraChaveDeTransferenciaFazHandoffSemChamarAIa() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Agente Keyword " + suffix, "admin.agkw." + suffix + "@example.com");
        String phone = "55119" + (System.nanoTime() % 100000000L);

        String instanceId = createInstance(token, "Instância Agente " + suffix);
        enableAiAgent(instanceId, token);

        sendInbound(instanceId, phone, "Quero falar com um atendente, por favor", "wamid-kw-" + suffix);

        String conversationId = waitForConversationIdByPhone(phone, token);
        JsonNode detail = waitForMessageCount(conversationId, token, 2);
        JsonNode lastMessage = detail.get("messages").get(1);
        assertThat(lastMessage.get("direction").asText()).isEqualTo("OUTBOUND");
        assertThat(lastMessage.get("content").asText()).contains("transferir");
        assertThat(lastMessage.get("aiGenerated").asBoolean()).isTrue();

        JsonNode conversation = waitForConversationByPhone(phone, token);
        assertThat(conversation.get("handlingMode").asText()).isEqualTo("HUMAN");
        assertThat(conversation.get("handedOffAt").isNull()).isFalse();

        Mockito.verify(aiClient, never()).completeJson(argThat(this::isAgentSystemPrompt), any());
    }

    @Test
    void humanoAssumeConversaEProximaMensagemNaoGeraRespostaDeIa() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Agente Assume " + suffix, "admin.agas." + suffix + "@example.com");
        String phone = "55119" + (System.nanoTime() % 100000000L);

        String instanceId = createInstance(token, "Instância Agente " + suffix);
        enableAiAgent(instanceId, token);

        tools.jackson.databind.JsonNode turn1 = agentTurnResult("Olá! Em que cidade você procura um imóvel?", Map.of(), null, 10, false, null);
        when(aiClient.completeJson(argThat(this::isAgentSystemPrompt), any())).thenReturn(turn1);

        sendInbound(instanceId, phone, "Oi, tudo bem?", "wamid-as1-" + suffix);
        String conversationId = waitForConversationIdByPhone(phone, token);
        waitForMessageCount(conversationId, token, 2);

        HttpResponse<String> assumeResponse = post("/api/v1/conversations/" + conversationId + "/assume", token, Map.of());
        assertThat(assumeResponse.statusCode()).isEqualTo(200);

        sendInbound(instanceId, phone, "Moro em São Paulo", "wamid-as2-" + suffix);

        // Gate roda de forma síncrona no webhook (ver WhatsAppWebhookService.handleInboundMessage):
        // a conversa já está com handedOffAt setado, então a mensagem não deveria nem entrar na fila do agente.
        JsonNode detail = objectMapper.readTree(get("/api/v1/conversations/" + conversationId, token).body());
        assertThat(detail.get("messages")).hasSize(3);
        Mockito.verify(aiClient, times(1)).completeJson(argThat(this::isAgentSystemPrompt), any());
    }

    @Test
    void instanciaComIaDesligadaContinuaRespondendoPorRegraDeAutoResposta() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Agente Regressão " + suffix, "admin.agreg." + suffix + "@example.com");
        String phone = "55119" + (System.nanoTime() % 100000000L);

        String instanceId = createInstance(token, "Instância Agente " + suffix);
        // IA permanece desligada (padrão) — sem chamar enableAiAgent.

        HttpResponse<String> ruleResponse = post("/api/v1/whatsapp/auto-reply-rules", token, Map.of(
                "triggerType", "ANY_MESSAGE",
                "responseMessage", "Obrigado pelo contato! Em breve um corretor irá te atender.",
                "active", true));
        assertThat(ruleResponse.statusCode()).isEqualTo(201);

        sendInbound(instanceId, phone, "Quero visitar o imóvel", "wamid-reg-" + suffix);

        String conversationId = waitForConversationIdByPhone(phone, token);
        JsonNode detail = waitForMessageCount(conversationId, token, 2);
        assertThat(detail.get("messages").get(1).get("direction").asText()).isEqualTo("OUTBOUND");
        assertThat(detail.get("messages").get(1).get("content").asText()).contains("Obrigado pelo contato");

        Mockito.verify(aiClient, never()).completeJson(argThat(this::isAgentSystemPrompt), any());
    }

    @Test
    void resumoDeMemoriaAtualizadoGeraNovaLinhaDeEmbedding() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Agente Embedding " + suffix, "admin.agemb." + suffix + "@example.com");
        String phone = "55119" + (System.nanoTime() % 100000000L);

        String instanceId = createInstance(token, "Instância Agente " + suffix);
        enableAiAgent(instanceId, token);

        String summary = "Cliente busca apartamento de 2 quartos em Belo Horizonte, orçamento até R$ 400 mil.";
        tools.jackson.databind.JsonNode turn = agentTurnResult("Anotado! Vou buscar opções para você.", Map.of("city", "Belo Horizonte"), summary, 50, false, null);
        when(aiClient.completeJson(argThat(this::isAgentSystemPrompt), any())).thenReturn(turn);

        sendInbound(instanceId, phone, "Busco um apartamento de 2 quartos em BH, até 400 mil", "wamid-emb-" + suffix);
        String leadId = waitForConversationLeadId(phone, token);
        JsonNode lead = waitForLeadCondition(leadId, token, l -> l.get("city") != null && "Belo Horizonte".equals(l.get("city").asText()));
        String clientId = lead.get("client").get("id").asText();

        int embeddingRows = waitForEmbeddingRowCount(UUID.fromString(tenantIdFromToken(token)), UUID.fromString(clientId), 1);
        assertThat(embeddingRows).isEqualTo(1);
    }

    private boolean isAgentSystemPrompt(String systemPrompt) {
        return systemPrompt != null && systemPrompt.contains("assistente comercial de IA");
    }

    private tools.jackson.databind.JsonNode agentTurnResult(String reply, Map<String, Object> extractedFields, String updatedMemorySummary,
                                      int leadQualityScore, boolean shouldHandoff, String handoffReason) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("reply", reply);
        body.put("extractedFields", extractedFields);
        body.put("updatedMemorySummary", updatedMemorySummary);
        body.put("leadQualityScore", leadQualityScore);
        body.put("shouldHandoff", shouldHandoff);
        body.put("handoffReason", handoffReason);
        return toolsObjectMapper.readTree(toolsObjectMapper.writeValueAsString(body));
    }

    private void sendInbound(String instanceId, String phone, String text, String messageId) throws Exception {
        String webhookToken = webhookTokenFor(instanceId);
        HttpResponse<String> response = post("/api/v1/webhooks/whatsapp/" + webhookToken, null, inboundMessagePayload(phone, text, messageId));
        assertThat(response.statusCode()).isEqualTo(200);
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

    private void enableAiAgent(String instanceId, String token) throws Exception {
        HttpResponse<String> response = patch("/api/v1/whatsapp/instances/" + instanceId + "/ai-agent", token, Map.of("enabled", true));
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(response.body()).get("aiAgentEnabled").asBoolean()).isTrue();
    }

    private void createDistributionRule(String token, String name) throws Exception {
        HttpResponse<String> response = post("/api/v1/pipeline/distribution-rules", token, Map.of(
                "name", name, "strategy", "ROUND_ROBIN"));
        assertThat(response.statusCode()).isEqualTo(201);
    }

    private String waitForConversationLeadId(String phone, String token) throws Exception {
        for (int i = 0; i < 50; i++) {
            JsonNode conversations = objectMapper.readTree(get("/api/v1/conversations", token).body());
            for (JsonNode conversation : conversations) {
                if (phone.equals(conversation.get("contactIdentifier").asText()) && !conversation.get("lead").isNull()) {
                    return conversation.get("lead").get("id").asText();
                }
            }
            Thread.sleep(200);
        }
        throw new AssertionError("Timeout esperando lead ser criado para o telefone " + phone);
    }

    private String waitForConversationIdByPhone(String phone, String token) throws Exception {
        for (int i = 0; i < 50; i++) {
            JsonNode conversations = objectMapper.readTree(get("/api/v1/conversations", token).body());
            for (JsonNode conversation : conversations) {
                if (phone.equals(conversation.get("contactIdentifier").asText())) {
                    return conversation.get("id").asText();
                }
            }
            Thread.sleep(200);
        }
        throw new AssertionError("Timeout esperando conversa ser criada para o telefone " + phone);
    }

    private JsonNode waitForConversationByPhone(String phone, String token) throws Exception {
        for (int i = 0; i < 50; i++) {
            JsonNode conversations = objectMapper.readTree(get("/api/v1/conversations", token).body());
            for (JsonNode conversation : conversations) {
                if (phone.equals(conversation.get("contactIdentifier").asText()) && "HUMAN".equals(conversation.get("handlingMode").asText())) {
                    return conversation;
                }
            }
            Thread.sleep(200);
        }
        throw new AssertionError("Timeout esperando conversa em modo humano para o telefone " + phone);
    }

    private JsonNode waitForLeadCondition(String leadId, String token, java.util.function.Predicate<JsonNode> condition) throws Exception {
        for (int i = 0; i < 50; i++) {
            JsonNode lead = objectMapper.readTree(get("/api/v1/leads/" + leadId, token).body()).get("lead");
            if (condition.test(lead)) {
                return lead;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("Timeout esperando condição do lead " + leadId);
    }

    private JsonNode waitForMessageCount(String conversationId, String token, int expectedCount) throws Exception {
        for (int i = 0; i < 50; i++) {
            JsonNode detail = objectMapper.readTree(get("/api/v1/conversations/" + conversationId, token).body());
            if (detail.get("messages").size() >= expectedCount) {
                return detail;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("Timeout esperando " + expectedCount + " mensagens na conversa " + conversationId);
    }

    private int waitForEmbeddingRowCount(UUID tenantId, UUID clientId, int expectedCount) throws Exception {
        for (int i = 0; i < 50; i++) {
            int count = countEmbeddingRows(tenantId, clientId);
            if (count >= expectedCount) {
                return count;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("Timeout esperando embedding de memória do cliente " + clientId);
    }

    private int countEmbeddingRows(UUID tenantId, UUID clientId) {
        // client_memory_embeddings tem RLS estrita: o TenantContext precisa
        // estar setado antes da query (a app agora conecta como crm_app, sem
        // bypassrls). O tenant vem do JWT do teste, não de um SELECT em clients
        // (que também é RLS — seria um ovo-e-galinha).
        try {
            TenantContext.set(tenantId);
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM client_memory_embeddings WHERE client_id = ?", Integer.class, clientId);
            return count == null ? 0 : count;
        } finally {
            TenantContext.clear();
        }
    }

    private String tenantIdFromToken(String jwt) {
        String payload = new String(java.util.Base64.getUrlDecoder().decode(jwt.split("\\.")[1]), java.nio.charset.StandardCharsets.UTF_8);
        try {
            return objectMapper.readTree(payload).get("tenantId").asText();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String webhookTokenFor(String instanceId) {
        ChannelInstance instance = whatsAppInstanceJpaRepository.findById(UUID.fromString(instanceId))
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

    private HttpResponse<String> patch(String path, String bearerToken, Object body) throws Exception {
        String json = objectMapper.writeValueAsString(body);
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .header("Content-Type", "application/json")
                .method("PATCH", HttpRequest.BodyPublishers.ofString(json));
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
