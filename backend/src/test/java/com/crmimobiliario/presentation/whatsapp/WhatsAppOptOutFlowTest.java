package com.crmimobiliario.presentation.whatsapp;

import com.crmimobiliario.domain.conversation.ChannelInstance;
import com.crmimobiliario.infrastructure.persistence.ChannelInstanceJpaRepository;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Cobre o "critério de pronto" do descadastro de WhatsApp (opt-out/STOP
 * detection): (1) inbound de descadastro registra e responde com exatamente
 * uma confirmação, sem acionar IA/automação/auto-resposta; (2) uma campanha
 * em massa para um número bloqueado falha de forma tratada, sem sequer tentar
 * a chamada ao WPPConnect; (3) reinclusão manual (DELETE) desbloqueia o
 * número para envios futuros. Ver WhatsAppFlowTest para o fluxo "feliz" de
 * WhatsApp sem opt-out.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.whatsapp.bulk-send-delay-ms=100")
class WhatsAppOptOutFlowTest {

    @LocalServerPort
    private int port;

    @MockitoBean
    private WppConnectApiClient wppConnectApiClient;

    @Autowired
    private ChannelInstanceJpaRepository whatsAppInstanceJpaRepository;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        Mockito.reset(wppConnectApiClient);
        when(wppConnectApiClient.createInstance(any(), any(), any())).thenReturn(new WppConnectInstanceResult("CONNECTING", "base64qrdata", null, "wpp-token"));
        when(wppConnectApiClient.sendTextMessage(any(), any(), any())).thenReturn(new WppConnectSendResult("wpp-msg-id", "success"));
    }

    @Test
    void inboundSairRegistraOptOutEEnviaUmaUnicaConfirmacao() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Opt-out " + suffix, "admin.optout." + suffix + "@example.com");
        String phone = "55119" + (System.nanoTime() % 100000000L);

        String instanceId = createInstance(token, "Instância " + suffix);
        String webhookToken = webhookTokenFor(instanceId);

        HttpResponse<String> webhookResponse = post("/api/v1/webhooks/whatsapp/" + webhookToken, null,
                inboundMessagePayload("inst-" + suffix, phone, "SAIR", "wamid-optout-" + suffix));
        assertThat(webhookResponse.statusCode()).isEqualTo(200);

        JsonNode optOuts = objectMapper.readTree(get("/api/v1/whatsapp/opt-outs?phone=" + phone, token).body());
        assertThat(optOuts).hasSize(1);
        assertThat(optOuts.get(0).get("phone").asText()).isEqualTo(phone);
        assertThat(optOuts.get(0).get("source").asText()).isEqualTo("INBOUND_KEYWORD");

        JsonNode conversations = objectMapper.readTree(get("/api/v1/conversations", token).body());
        String conversationId = conversations.get(0).get("id").asText();
        JsonNode detail = objectMapper.readTree(get("/api/v1/conversations/" + conversationId, token).body());
        JsonNode messages = detail.get("messages");
        assertThat(messages).hasSize(2);
        assertThat(messages.get(0).get("direction").asText()).isEqualTo("INBOUND");
        assertThat(messages.get(1).get("direction").asText()).isEqualTo("OUTBOUND");
        assertThat(messages.get(1).get("status").asText()).isEqualTo("SENT");

        // Nenhuma outra mensagem de saída foi disparada em cima do "SAIR" —
        // nem auto-resposta, nem eco de automação/IA (a instância nem tem
        // agente de IA ligado por padrão, mas o ponto é que só a confirmação
        // de opt-out aparece, e só uma vez).
        Mockito.verify(wppConnectApiClient, Mockito.times(1)).sendTextMessage(any(), any(), any());
    }

    @Test
    void campanhaEmMassaBloqueiaDestinatarioDescadastradoSemChamarWppConnect() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Opt-out Bulk " + suffix, "admin.optoutbulk." + suffix + "@example.com");
        String phoneBlocked = "5511900" + (System.nanoTime() % 1000000L);
        String phoneOk = "5511901" + (System.nanoTime() % 1000000L);

        String instanceId = createInstance(token, "Instância " + suffix);

        HttpResponse<String> registerOptOut = post("/api/v1/whatsapp/opt-outs", token, Map.of("phone", phoneBlocked, "reason", "Teste manual"));
        assertThat(registerOptOut.statusCode()).isEqualTo(201);

        String leadBlocked = createLead(token, "Lead Bloqueado " + suffix, phoneBlocked);
        String leadOk = createLead(token, "Lead OK " + suffix, phoneOk);

        HttpResponse<String> campaignResponse = post("/api/v1/whatsapp/bulk-campaigns", token, Map.of(
                "instanceId", instanceId,
                "name", "Campanha opt-out " + suffix,
                "messageContent", "Olá, temos novidades!",
                "leadIds", List.of(leadBlocked, leadOk)));
        assertThat(campaignResponse.statusCode()).isEqualTo(202);
        String campaignId = objectMapper.readTree(campaignResponse.body()).get("id").asText();

        JsonNode finalCampaign = waitForCampaignStatus(campaignId, token, "COMPLETED");
        assertThat(finalCampaign.get("sentCount").asInt()).isEqualTo(1);
        assertThat(finalCampaign.get("failedCount").asInt()).isEqualTo(1);

        JsonNode detail = objectMapper.readTree(get("/api/v1/whatsapp/bulk-campaigns/" + campaignId, token).body());
        JsonNode recipients = detail.get("recipients");
        boolean foundBlockedWithError = false;
        for (JsonNode recipient : recipients) {
            if (recipient.get("phone").asText().equals(phoneBlocked)) {
                assertThat(recipient.get("status").asText()).isEqualTo("FAILED");
                assertThat(recipient.get("errorMessage").asText()).contains("descadastrado");
                foundBlockedWithError = true;
            }
        }
        assertThat(foundBlockedWithError).isTrue();

        // O destinatário bloqueado nunca chegou a acionar o WPPConnect — só
        // o destinatário válido (phoneOk) gerou uma chamada real de envio.
        Mockito.verify(wppConnectApiClient, Mockito.times(1)).sendTextMessage(any(), org.mockito.ArgumentMatchers.eq(phoneOk), any());
    }

    @Test
    void reinclusaoManualDesbloqueiaONumeroParaEnviosFuturos() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Opt-out Realloc " + suffix, "admin.optoutrealloc." + suffix + "@example.com");
        String phone = "5511902" + (System.nanoTime() % 1000000L);

        HttpResponse<String> registerOptOut = post("/api/v1/whatsapp/opt-outs", token, Map.of("phone", phone, "reason", "Teste"));
        assertThat(registerOptOut.statusCode()).isEqualTo(201);
        String optOutId = objectMapper.readTree(registerOptOut.body()).get("id").asText();

        String instanceId = createInstance(token, "Instância " + suffix);
        String webhookToken = webhookTokenFor(instanceId);
        // Cria a conversa via um inbound qualquer (não é palavra de opt-out).
        post("/api/v1/webhooks/whatsapp/" + webhookToken, null,
                inboundMessagePayload("inst-" + suffix, phone, "Olá, quero mais informações", "wamid-realloc-a-" + suffix));

        JsonNode conversations = objectMapper.readTree(get("/api/v1/conversations", token).body());
        String conversationId = conversations.get(0).get("id").asText();

        // Enquanto bloqueado, o envio manual do corretor sem override falha
        // (422, mesmo padrão de BusinessException usado no resto da API —
        // ver GlobalExceptionHandler).
        HttpResponse<String> blockedSend = post("/api/v1/conversations/" + conversationId + "/messages", token,
                Map.of("content", "Olá! Vamos conversar."));
        assertThat(blockedSend.statusCode()).isEqualTo(422);

        HttpResponse<String> deleteResponse = delete("/api/v1/whatsapp/opt-outs/" + optOutId, token);
        assertThat(deleteResponse.statusCode()).isEqualTo(204);

        JsonNode optOutsAfter = objectMapper.readTree(get("/api/v1/whatsapp/opt-outs?phone=" + phone, token).body());
        assertThat(optOutsAfter).isEmpty();

        // ...e depois da reinclusão manual (remoção do bloqueio), o mesmo
        // envio funciona normalmente.
        HttpResponse<String> allowedSend = post("/api/v1/conversations/" + conversationId + "/messages", token,
                Map.of("content", "Olá! Vamos conversar."));
        assertThat(allowedSend.statusCode()).isEqualTo(201);
        JsonNode sentMessage = objectMapper.readTree(allowedSend.body());
        assertThat(sentMessage.get("status").asText()).isEqualTo("SENT");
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

    private HttpResponse<String> delete(String path, String bearerToken) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path)).DELETE();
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
