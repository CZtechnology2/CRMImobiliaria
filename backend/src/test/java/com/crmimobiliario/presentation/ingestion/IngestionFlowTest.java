package com.crmimobiliario.presentation.ingestion;

import com.crmimobiliario.application.auth.LoginResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Cobre o critério de "pronto" da Fase 5: um webhook de teste cria lead
 * automaticamente e cai na fila de distribuição da Fase 3 — além de
 * deduplicação na entrada, importação CSV com mapeamento de colunas, o
 * adaptador do Facebook Lead Ads, e isolamento entre tenants.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class IngestionFlowTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void webhookGenericoCriaLeadAutomaticamenteViaFila() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Webhook " + suffix, "admin.webhook." + suffix + "@example.com");
        String webhookToken = getWebhookToken(token);

        HttpResponse<String> ackResponse = post("/api/v1/webhooks/ingest/" + webhookToken, null, Map.of(
                "name", "Lead Webhook " + suffix,
                "email", "lead.webhook." + suffix + "@example.com",
                "source", "SITE"));
        assertThat(ackResponse.statusCode()).isEqualTo(202);
        JsonNode ack = objectMapper.readTree(ackResponse.body());
        assertThat(ack.get("status").asText()).isEqualTo("QUEUED");

        waitForLogStatus(token, ack.get("ingestionLogId").asText(), "PROCESSED");

        JsonNode leads = objectMapper.readTree(get("/api/v1/leads", token).body());
        assertThat(leads).hasSize(1);
        assertThat(leads.get(0).get("name").asText()).isEqualTo("Lead Webhook " + suffix);
        assertThat(leads.get(0).get("source").asText()).isEqualTo("SITE");
    }

    @Test
    void webhookComTokenInvalidoRetorna404() throws Exception {
        HttpResponse<String> response = post("/api/v1/webhooks/ingest/token-invalido-inexistente", null,
                Map.of("name", "X", "source", "SITE"));
        assertThat(response.statusCode()).isEqualTo(404);
    }

    @Test
    void segundoWebhookComMesmoEmailNaoCriaLeadDuplicadoEMarcaAtividade() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Dedup " + suffix, "admin.dedup." + suffix + "@example.com");
        String webhookToken = getWebhookToken(token);
        String email = "dup." + suffix + "@example.com";

        HttpResponse<String> first = post("/api/v1/webhooks/ingest/" + webhookToken, null,
                Map.of("name", "Lead 1", "email", email, "source", "SITE"));
        waitForLogStatus(token, objectMapper.readTree(first.body()).get("ingestionLogId").asText(), "PROCESSED");

        HttpResponse<String> second = post("/api/v1/webhooks/ingest/" + webhookToken, null,
                Map.of("name", "Lead 1 de novo", "email", email, "source", "FACEBOOK_ADS"));
        JsonNode duplicateLog = waitForLogStatus(
                token, objectMapper.readTree(second.body()).get("ingestionLogId").asText(), "DUPLICATE");
        assertThat(duplicateLog.get("leadId").isNull()).isFalse();

        JsonNode leads = objectMapper.readTree(get("/api/v1/leads", token).body());
        assertThat(leads).hasSize(1);

        JsonNode detail = objectMapper.readTree(get("/api/v1/leads/" + leads.get(0).get("id").asText(), token).body());
        boolean hasDuplicateActivity = false;
        for (JsonNode activity : detail.get("activities")) {
            if (activity.get("type").asText().equals("DUPLICATE_RECEIVED")) hasDuplicateActivity = true;
        }
        assertThat(hasDuplicateActivity).isTrue();
    }

    @Test
    void webhookFacebookLeadAdsMapeiaFieldDataCorretamente() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária FB " + suffix, "admin.fb." + suffix + "@example.com");
        String webhookToken = getWebhookToken(token);

        Map<String, Object> payload = Map.of(
                "leadgenId", "1234567890",
                "fieldData", List.of(
                        Map.of("name", "full_name", "values", List.of("Lead Facebook " + suffix)),
                        Map.of("name", "email", "values", List.of("lead.fb." + suffix + "@example.com"))));

        HttpResponse<String> response = post("/api/v1/webhooks/ingest/" + webhookToken + "/facebook-lead-ads", null, payload);
        assertThat(response.statusCode()).isEqualTo(202);
        waitForLogStatus(token, objectMapper.readTree(response.body()).get("ingestionLogId").asText(), "PROCESSED");

        JsonNode leads = objectMapper.readTree(get("/api/v1/leads", token).body());
        assertThat(leads).hasSize(1);
        assertThat(leads.get(0).get("name").asText()).isEqualTo("Lead Facebook " + suffix);
        assertThat(leads.get(0).get("source").asText()).isEqualTo("FACEBOOK_ADS");
    }

    @Test
    void importacaoCsvCriaLeadsComMapeamentoDeColunas() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária CSV " + suffix, "admin.csv." + suffix + "@example.com");

        String csvContent = "nome_completo,email_contato,telefone\n"
                + "Lead CSV 1 " + suffix + ",csv1." + suffix + "@example.com,11999990001\n"
                + "Lead CSV 2 " + suffix + ",csv2." + suffix + "@example.com,11999990002\n";
        String mappingJson = objectMapper.writeValueAsString(Map.of(
                "mapping", Map.of("name", "nome_completo", "email", "email_contato", "phone", "telefone"),
                "defaultSource", "IMPORT"));

        SimpleHttpResponse previewResponse = postMultipart("/api/v1/leads/import/preview", token, csvContent, null);
        assertThat(previewResponse.statusCode()).isEqualTo(200);
        JsonNode preview = objectMapper.readTree(previewResponse.body());
        assertThat(preview.get("columns")).hasSize(3);

        SimpleHttpResponse importResponse = postMultipart("/api/v1/leads/import", token, csvContent, mappingJson);
        assertThat(importResponse.statusCode()).isEqualTo(200);
        JsonNode result = objectMapper.readTree(importResponse.body());
        assertThat(result.get("totalRows").asInt()).isEqualTo(2);
        assertThat(result.get("queuedCount").asInt()).isEqualTo(2);

        JsonNode leads = pollUntilLeadCount(token, 2);
        assertThat(leads).hasSize(2);
    }

    @Test
    void mesmoWebhookEnviado5vezesCriaApenasUmLeadERetryRetornaMesmoLeadId() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Retry " + suffix, "admin.retry." + suffix + "@example.com");
        String webhookToken = getWebhookToken(token);

        // Corpo idêntico em todas as 5 tentativas — sem external_id natural
        // (endpoint genérico), a trava de idempotência cai no hash do payload:
        // mesmo conteúdo, mesmo hash, mesma reserva.
        Map<String, Object> payload = Map.of(
                "name", "Lead Retry " + suffix,
                "email", "lead.retry." + suffix + "@example.com",
                "source", "SITE");

        HttpResponse<String> first = post("/api/v1/webhooks/ingest/" + webhookToken, null, payload);
        assertThat(first.statusCode()).isEqualTo(202);
        String logId = objectMapper.readTree(first.body()).get("ingestionLogId").asText();
        JsonNode processedLog = waitForLogStatus(token, logId, "PROCESSED");
        String leadId = processedLog.get("leadId").asText();

        for (int attempt = 2; attempt <= 5; attempt++) {
            HttpResponse<String> retry = post("/api/v1/webhooks/ingest/" + webhookToken, null, payload);
            assertThat(retry.statusCode()).as("tentativa %d deve responder 200, não erro", attempt).isEqualTo(200);
            JsonNode retryBody = objectMapper.readTree(retry.body());
            assertThat(retryBody.get("ingestionLogId").asText()).isEqualTo(logId);
        }

        JsonNode logs = objectMapper.readTree(get("/api/v1/webhooks/config/logs", token).body());
        int matchingLogs = 0;
        for (JsonNode logEntry : logs) {
            if (logEntry.get("id").asText().equals(logId)) {
                matchingLogs++;
                assertThat(logEntry.get("leadId").asText()).isEqualTo(leadId);
            }
        }
        assertThat(matchingLogs).as("só deve existir 1 log de ingestão para as 5 tentativas").isEqualTo(1);

        JsonNode leads = objectMapper.readTree(get("/api/v1/leads", token).body());
        assertThat(leads).hasSize(1);
        assertThat(leads.get(0).get("id").asText()).isEqualTo(leadId);
    }

    @Test
    void reimportarMesmoCsvNaoDuplicaLeads() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Reimport " + suffix, "admin.reimport." + suffix + "@example.com");

        String csvContent = "nome_completo,email_contato,telefone\n"
                + "Lead Reimport 1 " + suffix + ",reimport1." + suffix + "@example.com,11999990101\n"
                + "Lead Reimport 2 " + suffix + ",reimport2." + suffix + "@example.com,11999990102\n";
        String mappingJson = objectMapper.writeValueAsString(Map.of(
                "mapping", Map.of("name", "nome_completo", "email", "email_contato", "phone", "telefone"),
                "defaultSource", "IMPORT"));

        SimpleHttpResponse firstImport = postMultipart("/api/v1/leads/import", token, csvContent, mappingJson);
        assertThat(firstImport.statusCode()).isEqualTo(200);
        JsonNode firstResult = objectMapper.readTree(firstImport.body());
        assertThat(firstResult.get("queuedCount").asInt()).isEqualTo(2);
        assertThat(firstResult.get("duplicateCount").asInt()).isEqualTo(0);

        JsonNode leadsAfterFirst = pollUntilLeadCount(token, 2);
        assertThat(leadsAfterFirst).hasSize(2);

        // Mesmo arquivo (mesmo nome, mesmo conteúdo) reimportado — cada linha
        // gera o mesmo external_id de idempotência da primeira vez.
        SimpleHttpResponse secondImport = postMultipart("/api/v1/leads/import", token, csvContent, mappingJson);
        assertThat(secondImport.statusCode()).isEqualTo(200);
        JsonNode secondResult = objectMapper.readTree(secondImport.body());
        assertThat(secondResult.get("queuedCount").asInt()).isEqualTo(0);
        assertThat(secondResult.get("duplicateCount").asInt()).isEqualTo(2);

        JsonNode leadsAfterSecond = objectMapper.readTree(get("/api/v1/leads", token).body());
        assertThat(leadsAfterSecond).hasSize(2);
    }

    @Test
    void doisTenantsNaoEnxergamLeadsCapturadosUmDoOutro() throws Exception {
        String suffix = uniqueSuffix();
        String tokenA = registerTenant("Imobiliária IngestIso A " + suffix, "admin.ingestisoa." + suffix + "@example.com");
        String tokenB = registerTenant("Imobiliária IngestIso B " + suffix, "admin.ingestisob." + suffix + "@example.com");
        String webhookTokenA = getWebhookToken(tokenA);

        HttpResponse<String> ackResponse = post("/api/v1/webhooks/ingest/" + webhookTokenA, null,
                Map.of("name", "Lead Iso A " + suffix, "source", "SITE"));
        waitForLogStatus(tokenA, objectMapper.readTree(ackResponse.body()).get("ingestionLogId").asText(), "PROCESSED");

        JsonNode leadsA = objectMapper.readTree(get("/api/v1/leads", tokenA).body());
        JsonNode leadsB = objectMapper.readTree(get("/api/v1/leads", tokenB).body());
        assertThat(leadsA).hasSize(1);
        assertThat(leadsB).isEmpty();
    }

    private String getWebhookToken(String token) throws Exception {
        JsonNode config = objectMapper.readTree(get("/api/v1/webhooks/config", token).body());
        return config.get("webhookToken").asText();
    }

    private JsonNode waitForLogStatus(String token, String logId, String expectedStatus) throws Exception {
        for (int i = 0; i < 75; i++) {
            JsonNode logs = objectMapper.readTree(get("/api/v1/webhooks/config/logs", token).body());
            for (JsonNode logEntry : logs) {
                if (logEntry.get("id").asText().equals(logId)) {
                    String status = logEntry.get("status").asText();
                    if (status.equals(expectedStatus)) return logEntry;
                    if (status.equals("FAILED")) {
                        fail("Ingestão falhou: " + logEntry.get("errorMessage").asText());
                    }
                }
            }
            Thread.sleep(200);
        }
        throw new AssertionError("Timeout esperando log " + logId + " atingir status " + expectedStatus);
    }

    private JsonNode pollUntilLeadCount(String token, int expectedCount) throws Exception {
        JsonNode leads = objectMapper.readTree(get("/api/v1/leads", token).body());
        for (int i = 0; i < 75 && leads.size() < expectedCount; i++) {
            Thread.sleep(200);
            leads = objectMapper.readTree(get("/api/v1/leads", token).body());
        }
        return leads;
    }

    private String registerTenant(String tenantName, String email) throws Exception {
        HttpResponse<String> response = post("/api/v1/auth/register-tenant", null, Map.of(
                "tenantName", tenantName,
                "adminName", "Admin",
                "adminEmail", email,
                "adminPassword", "senhaSegura123"));
        assertThat(response.statusCode()).isEqualTo(200);
        return objectMapper.readValue(response.body(), LoginResponse.class).accessToken();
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

    private SimpleHttpResponse postMultipart(String path, String bearerToken, String csvContent, String mappingJson) {
        ByteArrayResource resource = new ByteArrayResource(csvContent.getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getFilename() {
                return "leads.csv";
            }
        };

        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        org.springframework.http.HttpHeaders fileHeaders = new org.springframework.http.HttpHeaders();
        fileHeaders.setContentType(MediaType.parseMediaType("text/csv"));
        form.add("file", new HttpEntity<>(resource, fileHeaders));
        if (mappingJson != null) {
            form.add("mapping", mappingJson);
        }

        org.springframework.http.HttpHeaders requestHeaders = new org.springframework.http.HttpHeaders();
        requestHeaders.setBearerAuth(bearerToken);
        requestHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);

        try {
            org.springframework.http.ResponseEntity<String> response = new RestTemplate().exchange(
                    baseUrl() + path, HttpMethod.POST, new HttpEntity<>(form, requestHeaders), String.class);
            return new SimpleHttpResponse(response.getStatusCode().value(), response.getBody());
        } catch (org.springframework.web.client.HttpStatusCodeException ex) {
            return new SimpleHttpResponse(ex.getStatusCode().value(), ex.getResponseBodyAsString());
        }
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private String uniqueSuffix() {
        return Long.toString(System.nanoTime());
    }

    private record SimpleHttpResponse(int statusCode, String body) {
    }
}
