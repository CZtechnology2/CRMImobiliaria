package com.crmimobiliario.presentation.audit;

import com.crmimobiliario.application.auth.LoginResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Critérios de pronto da trilha de auditoria (Fase 16):
 * 1. toda mutação nas entidades listadas gera 1 linha com ator, request_id e diff;
 * 2. UPDATE/DELETE em audit_log pelo usuário da aplicação falha;
 * 3. a tela filtra e exibe os eventos (isolados por tenant);
 * + PII nunca vaza em claro; request_id atravessa a fila.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuditFlowTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void mutacaoGeraUmaLinhaComAtorRequestIdEDiff() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Aud " + suffix, "admin.aud." + suffix + "@example.com");

        String leadId = objectMapper.readTree(
                post("/api/v1/leads", token, null, Map.of("name", "Lead " + suffix, "source", "SITE")).body()).get("id").asText();

        String requestId = "req-teste-" + suffix;
        HttpResponse<String> upd = put("/api/v1/leads/" + leadId, token, requestId, Map.of(
                "name", "Lead " + suffix + " editado", "source", "SITE", "status", "CONTACTED"));
        assertThat(upd.statusCode()).isEqualTo(200);

        JsonNode page = objectMapper.readTree(get("/api/v1/audit?action=lead.updated&resourceId=" + leadId, token).body());
        assertThat(page.get("items")).hasSize(1);
        JsonNode row = page.get("items").get(0);
        assertThat(row.get("actorRole").asText()).isEqualTo("TENANT_ADMIN");
        assertThat(row.get("actorName").asText()).isEqualTo("Admin");
        assertThat(row.get("requestId").asText()).isEqualTo(requestId);
        assertThat(row.get("resourceId").asText()).isEqualTo(leadId);
        // diff só dos campos que mudaram
        assertThat(row.get("after").get("name").asText()).isEqualTo("Lead " + suffix + " editado");
        assertThat(row.get("after").get("status").asText()).isEqualTo("CONTACTED");
        assertThat(row.get("before").has("source")).isFalse(); // não mudou -> não aparece
    }

    @Test
    void aplicacaoNaoConsegueAlterarNemApagarAuditLog() {
        assertThatThrownBy(() -> jdbcTemplate.execute("UPDATE audit_log SET summary = 'x' WHERE false"))
                .hasStackTraceContaining("permission denied for table audit_log");
        assertThatThrownBy(() -> jdbcTemplate.execute("DELETE FROM audit_log WHERE false"))
                .hasStackTraceContaining("permission denied for table audit_log");
    }

    @Test
    void doisTenantsNaoVeemAuditoriaUmDoOutro() throws Exception {
        String suffix = uniqueSuffix();
        String tokenA = registerTenant("AudIso A " + suffix, "admin.audisoa." + suffix + "@example.com");
        String tokenB = registerTenant("AudIso B " + suffix, "admin.audisob." + suffix + "@example.com");

        post("/api/v1/leads", tokenA, null, Map.of("name", "Lead A " + suffix, "source", "SITE"));

        JsonNode pageB = objectMapper.readTree(get("/api/v1/audit", tokenB).body());
        assertThat(pageB.get("items")).isEmpty();

        JsonNode pageA = objectMapper.readTree(get("/api/v1/audit", tokenA).body());
        assertThat(pageA.get("items").size()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void senhaNuncaApareceNaTrilhaEEmailMascarado() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("AudPii " + suffix, "admin.audpii." + suffix + "@example.com");

        String userEmail = "corretor.pii." + suffix + "@example.com";
        post("/api/v1/users", token, null, Map.of(
                "name", "Corretor PII", "email", userEmail, "initialPassword", "segredoSuperSecreto123", "role", "AGENT"));

        JsonNode page = objectMapper.readTree(get("/api/v1/audit?action=user.created", token).body());
        JsonNode after = page.get("items").get(0).get("after");
        String afterJson = after.toString();
        assertThat(afterJson).doesNotContain("segredoSuperSecreto123");
        assertThat(afterJson).doesNotContain("passwordHash");
        assertThat(afterJson).doesNotContain(userEmail); // e-mail entra mascarado, não em claro
        assertThat(after.get("email").asText()).contains("***");
    }

    @Test
    void requestIdAtravessaAFilaAteOConsumidor() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("AudFila " + suffix, "admin.audfila." + suffix + "@example.com");

        String webhookToken = jdbcTemplate.queryForObject(
                "SELECT webhook_token FROM tenants WHERE slug LIKE ?", String.class, "audfila-" + suffix + "%");

        String requestId = "req-webhook-" + suffix;
        HttpResponse<String> ack = post("/api/v1/webhooks/ingest/" + webhookToken, null, requestId, Map.of(
                "name", "Lead Webhook " + suffix, "email", "lead.wh." + suffix + "@example.com", "phone", "11999990000"));
        assertThat(ack.statusCode()).isEqualTo(202);

        JsonNode row = null;
        for (int i = 0; i < 50 && row == null; i++) {
            JsonNode page = objectMapper.readTree(get("/api/v1/audit?action=lead.created", token).body());
            for (JsonNode item : page.get("items")) {
                if (requestId.equals(item.path("requestId").asText())) {
                    row = item;
                }
            }
            if (row == null) {
                Thread.sleep(200);
            }
        }
        assertThat(row).as("linha de auditoria da criação via webhook com o request_id propagado").isNotNull();
        assertThat(row.get("actorRole").asText()).isEqualTo("WEBHOOK");
        assertThat(row.get("actorUserId").isNull()).isTrue();
    }

    // --- helpers ---

    private String registerTenant(String tenantName, String email) throws Exception {
        HttpResponse<String> response = post("/api/v1/auth/register-tenant", null, null, Map.of(
                "tenantName", tenantName, "adminName", "Admin", "adminEmail", email, "adminPassword", "senhaSegura123"));
        assertThat(response.statusCode()).isEqualTo(200);
        return objectMapper.readValue(response.body(), LoginResponse.class).accessToken();
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        return httpClient.send(HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .header("Authorization", "Bearer " + token).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String token, String requestId, Object body) throws Exception {
        return send("POST", path, token, requestId, body);
    }

    private HttpResponse<String> put(String path, String token, String requestId, Object body) throws Exception {
        return send("PUT", path, token, requestId, body);
    }

    private HttpResponse<String> send(String method, String path, String token, String requestId, Object body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)));
        if (token != null) builder.header("Authorization", "Bearer " + token);
        if (requestId != null) builder.header("X-Request-Id", requestId);
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private String uniqueSuffix() {
        return Long.toString(System.nanoTime(), 36);
    }
}
