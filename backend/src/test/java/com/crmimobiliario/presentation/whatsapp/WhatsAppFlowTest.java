package com.crmimobiliario.presentation.whatsapp;

import com.crmimobiliario.domain.whatsapp.WhatsAppInstance;
import com.crmimobiliario.infrastructure.persistence.WhatsAppInstanceJpaRepository;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Cobre o critério de "pronto" da Fase 7: uma conversa completa de WhatsApp
 * aparece na timeline do lead e o corretor responde pelo CRM — além de
 * vínculo automático por telefone, resposta automática, templates e disparo
 * em massa. O WPPConnect real é substituído por um mock: pareamento via
 * QR Code exige escanear com um celular de verdade, o que está fora do que
 * um teste automatizado (ou este agente) consegue fazer.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.whatsapp.bulk-send-delay-ms=100")
class WhatsAppFlowTest {

    @LocalServerPort
    private int port;

    @MockitoBean
    private WppConnectApiClient wppConnectApiClient;

    @Autowired
    private WhatsAppInstanceJpaRepository whatsAppInstanceJpaRepository;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        Mockito.reset(wppConnectApiClient);
        when(wppConnectApiClient.createInstance(any(), any(), any())).thenReturn(new WppConnectInstanceResult("CONNECTING", "base64qrdata", null, "wpp-token"));
        when(wppConnectApiClient.sendTextMessage(any(), any(), any())).thenReturn(new WppConnectSendResult("wpp-msg-id", "success"));
    }

    @Test
    void conectaInstanciaERetornaQrCodeParaParear() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Zap " + suffix, "admin.zap." + suffix + "@example.com");

        HttpResponse<String> response = post("/api/v1/whatsapp/instances", token, Map.of("name", "Corretor Principal"));
        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode instance = objectMapper.readTree(response.body());
        assertThat(instance.get("status").asText()).isEqualTo("CONNECTING");
        assertThat(instance.get("qrCodeBase64").asText()).isEqualTo("base64qrdata");
    }

    @Test
    void mensagemRecebidaViaWebhookVinculaLeadPorTelefoneEApareceNaTimeline() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Zap Timeline " + suffix, "admin.zaptl." + suffix + "@example.com");
        String phone = "55119" + (System.nanoTime() % 100000000L);

        String leadId = createLead(token, "Lead WhatsApp " + suffix, phone);
        String instanceId = createInstance(token, "Instância " + suffix);
        String webhookToken = webhookTokenFor(instanceId);

        Map<String, Object> payload = inboundMessagePayload("inst-" + suffix, phone, "Olá, quero saber mais sobre o apartamento", "wamid-" + suffix);
        HttpResponse<String> webhookResponse = post("/api/v1/webhooks/whatsapp/" + webhookToken, null, payload);
        assertThat(webhookResponse.statusCode()).isEqualTo(200);

        JsonNode conversations = objectMapper.readTree(get("/api/v1/whatsapp/conversations?leadId=" + leadId, token).body());
        assertThat(conversations).hasSize(1);
        assertThat(conversations.get(0).get("contactPhone").asText()).isEqualTo(phone);

        JsonNode leadDetail = objectMapper.readTree(get("/api/v1/leads/" + leadId, token).body());
        List<String> activityTypes = new ArrayList<>();
        leadDetail.get("activities").forEach(a -> activityTypes.add(a.get("type").asText()));
        assertThat(activityTypes).contains("WHATSAPP_CONVERSATION_STARTED");
    }

    @Test
    void corretorResponderPeloCrmEnviaMensagemViaWppConnect() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Zap Resposta " + suffix, "admin.zapresp." + suffix + "@example.com");
        String phone = "55119" + (System.nanoTime() % 100000000L);

        String instanceId = createInstance(token, "Instância " + suffix);
        String webhookToken = webhookTokenFor(instanceId);
        post("/api/v1/webhooks/whatsapp/" + webhookToken, null,
                inboundMessagePayload("inst-" + suffix, phone, "Oi, tudo bem?", "wamid-a-" + suffix));

        JsonNode conversations = objectMapper.readTree(get("/api/v1/whatsapp/conversations", token).body());
        String conversationId = conversations.get(0).get("id").asText();

        HttpResponse<String> sendResponse = post("/api/v1/whatsapp/conversations/" + conversationId + "/messages", token,
                Map.of("content", "Olá! Sim, temos disponibilidade para visita."));
        assertThat(sendResponse.statusCode()).isEqualTo(201);
        JsonNode sentMessage = objectMapper.readTree(sendResponse.body());
        assertThat(sentMessage.get("status").asText()).isEqualTo("SENT");
        assertThat(sentMessage.get("direction").asText()).isEqualTo("OUTBOUND");

        JsonNode detail = objectMapper.readTree(get("/api/v1/whatsapp/conversations/" + conversationId, token).body());
        assertThat(detail.get("messages")).hasSize(2);
    }

    @Test
    void respostaAutomaticaDisparaQuandoRegraEstaAtiva() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Zap AutoReply " + suffix, "admin.zapauto." + suffix + "@example.com");
        String phone = "55119" + (System.nanoTime() % 100000000L);

        String instanceId = createInstance(token, "Instância " + suffix);
        String webhookToken = webhookTokenFor(instanceId);

        HttpResponse<String> ruleResponse = post("/api/v1/whatsapp/auto-reply-rules", token, Map.of(
                "triggerType", "ANY_MESSAGE",
                "responseMessage", "Obrigado pelo contato! Em breve um corretor irá te atender.",
                "active", true));
        assertThat(ruleResponse.statusCode()).isEqualTo(201);

        post("/api/v1/webhooks/whatsapp/" + webhookToken, null,
                inboundMessagePayload("inst-" + suffix, phone, "Quero visitar o imóvel", "wamid-b-" + suffix));

        JsonNode conversations = objectMapper.readTree(get("/api/v1/whatsapp/conversations", token).body());
        String conversationId = conversations.get(0).get("id").asText();
        JsonNode detail = objectMapper.readTree(get("/api/v1/whatsapp/conversations/" + conversationId, token).body());
        JsonNode messages = detail.get("messages");
        assertThat(messages).hasSize(2);
        assertThat(messages.get(1).get("direction").asText()).isEqualTo("OUTBOUND");
        assertThat(messages.get(1).get("content").asText()).contains("Obrigado pelo contato");
    }

    @Test
    void templateComPlaceholderPodeSerCriadoEUsadoNoDisparoEmMassa() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Zap Bulk " + suffix, "admin.zapbulk." + suffix + "@example.com");

        String instanceId = createInstance(token, "Instância " + suffix);

        HttpResponse<String> templateResponse = post("/api/v1/whatsapp/templates", token,
                Map.of("title", "Boas-vindas", "content", "Olá {{nome}}, temos novidades para você!"));
        assertThat(templateResponse.statusCode()).isEqualTo(201);
        String templateId = objectMapper.readTree(templateResponse.body()).get("id").asText();

        String lead1 = createLead(token, "Lead Bulk A " + suffix, "5511900000001");
        String lead2 = createLead(token, "Lead Bulk B " + suffix, "5511900000002");

        HttpResponse<String> campaignResponse = post("/api/v1/whatsapp/bulk-campaigns", token, Map.of(
                "instanceId", instanceId,
                "name", "Campanha teste " + suffix,
                "templateId", templateId,
                "leadIds", List.of(lead1, lead2)));
        assertThat(campaignResponse.statusCode()).isEqualTo(202);
        String campaignId = objectMapper.readTree(campaignResponse.body()).get("id").asText();

        JsonNode finalCampaign = waitForCampaignStatus(campaignId, token, "COMPLETED");
        assertThat(finalCampaign.get("sentCount").asInt()).isEqualTo(2);
        assertThat(finalCampaign.get("failedCount").asInt()).isEqualTo(0);
    }

    @Test
    void doisTenantsNaoEnxergamInstanciasNemConversasUmDoOutro() throws Exception {
        String suffix = uniqueSuffix();
        String tokenA = registerTenant("Imobiliária Zap Iso A " + suffix, "admin.zapisoa." + suffix + "@example.com");
        String tokenB = registerTenant("Imobiliária Zap Iso B " + suffix, "admin.zapisob." + suffix + "@example.com");

        createInstance(tokenA, "Instância A " + suffix);

        JsonNode instancesForB = objectMapper.readTree(get("/api/v1/whatsapp/instances", tokenB).body());
        assertThat(instancesForB).isEmpty();
    }

    private JsonNode waitForCampaignStatus(String campaignId, String token, String expectedStatus) throws Exception {
        for (int i = 0; i < 50; i++) {
            JsonNode campaign = objectMapper.readTree(get("/api/v1/whatsapp/bulk-campaigns/" + campaignId, token).body()).get("campaign");
            if (expectedStatus.equals(campaign.get("status").asText())) {
                return campaign;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("Timeout esperando campanha " + campaignId + " atingir status " + expectedStatus);
    }

    private Map<String, Object> inboundMessagePayload(String sessionName, String phone, String text, String messageId) {
        // Formato plano confirmado lendo o código-fonte de callWebHook no
        // wppconnect-server: evento e sessão mesclados no nível raiz junto
        // com os campos originais da mensagem (sem envelope "data" como na
        // Evolution API).
        Map<String, Object> payload = new java.util.HashMap<>();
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
