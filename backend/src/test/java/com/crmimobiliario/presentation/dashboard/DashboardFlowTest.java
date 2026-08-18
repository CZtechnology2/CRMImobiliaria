package com.crmimobiliario.presentation.dashboard;

import com.crmimobiliario.application.auth.LoginResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cobre o critério de "pronto" da Fase 4: o dashboard reflete dados reais do
 * tenant (cards agregados e gráficos) e a meta do mês pode ser configurada e
 * acompanhada — além do isolamento entre tenants nas novas métricas.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DashboardFlowTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void resumoDoDashboardRefleteLeadsCriadosEAgentesDisponiveis() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Dash " + suffix, "admin.dash." + suffix + "@example.com");

        createAgent(token, "agente.dash." + suffix + "@example.com");
        createLead(token, "Lead Dash " + suffix);

        JsonNode summary = objectMapper.readTree(get("/api/v1/dashboard/summary", token).body());
        assertThat(summary.get("leadsToday").asLong()).isEqualTo(1);
        assertThat(summary.get("leadsLast7Days").asLong()).isEqualTo(1);
        assertThat(summary.get("leadsWaiting").asLong()).isEqualTo(1);
        assertThat(summary.get("agentsAvailable").asLong()).isEqualTo(1);
        assertThat(summary.get("agentsUnavailable").asLong()).isEqualTo(0);
        assertThat(summary.get("monthlyGoal").get("targetWonCount").asInt()).isEqualTo(0);
    }

    @Test
    void graficosAgregadosRefletemOrigemStatusFunilEPerformanceDeCorretores() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Charts " + suffix, "admin.charts." + suffix + "@example.com");

        String agentId = createAgent(token, "agente.charts." + suffix + "@example.com");
        JsonNode lead = createLead(token, "Lead Charts " + suffix);
        String leadId = lead.get("id").asText();

        assignLead(token, leadId, agentId);
        post("/api/v1/leads/" + leadId + "/notes", token, Map.of("content", "Primeiro contato"));
        updateLeadStatus(token, leadId, "WON");

        JsonNode charts = objectMapper.readTree(get("/api/v1/dashboard/charts?days=30", token).body());

        boolean hasSiteSource = false;
        for (JsonNode entry : charts.get("leadsBySource")) {
            if (entry.get("key").asText().equals("SITE")) hasSiteSource = true;
        }
        assertThat(hasSiteSource).isTrue();

        assertThat(charts.get("funnel").size()).isEqualTo(6);

        boolean agentFound = false;
        for (JsonNode entry : charts.get("agentPerformance")) {
            if (entry.get("userId").asText().equals(agentId)) {
                agentFound = true;
                assertThat(entry.get("won").asLong()).isEqualTo(1);
            }
        }
        assertThat(agentFound).isTrue();

        boolean agentInRanking = false;
        for (JsonNode entry : charts.get("ranking")) {
            if (entry.get("userId").asText().equals(agentId)) agentInRanking = true;
        }
        assertThat(agentInRanking).isTrue();
    }

    @Test
    void metaDoMesPodeSerConfiguradaERefleteVendasFechadas() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Goal " + suffix, "admin.goal." + suffix + "@example.com");

        HttpResponse<String> setGoalResponse = put("/api/v1/dashboard/goal", token, Map.of("targetWonCount", 10));
        assertThat(setGoalResponse.statusCode()).isEqualTo(200);
        JsonNode goal = objectMapper.readTree(setGoalResponse.body());
        assertThat(goal.get("targetWonCount").asInt()).isEqualTo(10);
        assertThat(goal.get("currentWonCount").asLong()).isEqualTo(0);

        JsonNode lead = createLead(token, "Lead Goal " + suffix);
        updateLeadStatus(token, lead.get("id").asText(), "WON");

        JsonNode goalAfter = objectMapper.readTree(get("/api/v1/dashboard/goal", token).body());
        assertThat(goalAfter.get("currentWonCount").asLong()).isEqualTo(1);
        assertThat(goalAfter.get("targetWonCount").asInt()).isEqualTo(10);
    }

    @Test
    void agenteSemPermissaoNaoConsegueConfigurarMeta() throws Exception {
        String suffix = uniqueSuffix();
        String adminToken = registerTenant("Imobiliária GoalPerm " + suffix, "admin.goalperm." + suffix + "@example.com");

        String agentEmail = "agente.goalperm." + suffix + "@example.com";
        post("/api/v1/users", adminToken, Map.of(
                "name", "Corretor", "email", agentEmail, "initialPassword", "senhaSegura123", "role", "AGENT"));
        LoginResponse agentSession = login(agentEmail, "senhaSegura123");

        HttpResponse<String> response = put("/api/v1/dashboard/goal", agentSession.accessToken(), Map.of("targetWonCount", 5));
        assertThat(response.statusCode()).isEqualTo(403);
    }

    @Test
    void doisTenantsNaoEnxergamMetricasUmDoOutro() throws Exception {
        String suffix = uniqueSuffix();
        String tokenA = registerTenant("Imobiliária DashIso A " + suffix, "admin.dashisoa." + suffix + "@example.com");
        String tokenB = registerTenant("Imobiliária DashIso B " + suffix, "admin.dashisob." + suffix + "@example.com");

        createLead(tokenA, "Lead privado A " + suffix);
        createLead(tokenA, "Lead privado A2 " + suffix);

        JsonNode summaryA = objectMapper.readTree(get("/api/v1/dashboard/summary", tokenA).body());
        JsonNode summaryB = objectMapper.readTree(get("/api/v1/dashboard/summary", tokenB).body());

        assertThat(summaryA.get("leadsToday").asLong()).isEqualTo(2);
        assertThat(summaryB.get("leadsToday").asLong()).isEqualTo(0);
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

    private LoginResponse login(String email, String password) throws Exception {
        HttpResponse<String> response = post("/api/v1/auth/login", null, Map.of("email", email, "password", password));
        assertThat(response.statusCode()).isEqualTo(200);
        return objectMapper.readValue(response.body(), LoginResponse.class);
    }

    private String createAgent(String token, String email) throws Exception {
        HttpResponse<String> response = post("/api/v1/users", token, Map.of(
                "name", "Corretor", "email", email, "initialPassword", "senhaSegura123", "role", "AGENT"));
        assertThat(response.statusCode()).isEqualTo(201);
        return objectMapper.readTree(response.body()).get("id").asText();
    }

    private JsonNode createLead(String token, String name) throws Exception {
        HttpResponse<String> response = post("/api/v1/leads", token, Map.of("name", name, "source", "SITE"));
        assertThat(response.statusCode()).isEqualTo(201);
        return objectMapper.readTree(response.body());
    }

    private void assignLead(String token, String leadId, String userId) throws Exception {
        HttpResponse<String> response = post("/api/v1/leads/" + leadId + "/assign", token, Map.of("userId", userId));
        assertThat(response.statusCode()).isEqualTo(200);
    }

    private void updateLeadStatus(String token, String leadId, String status) throws Exception {
        JsonNode current = objectMapper.readTree(get("/api/v1/leads/" + leadId, token).body()).get("lead");
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("name", current.get("name").asText());
        body.put("source", current.get("source").asText());
        body.put("status", status);
        if (current.get("responsible") != null && !current.get("responsible").isNull()) {
            body.put("responsibleUserId", current.get("responsible").get("id").asText());
        }
        HttpResponse<String> response = put("/api/v1/leads/" + leadId, token, body);
        assertThat(response.statusCode()).isEqualTo(200);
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

    private HttpResponse<String> put(String path, String bearerToken, Object body) throws Exception {
        String json = objectMapper.writeValueAsString(body);
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json));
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
