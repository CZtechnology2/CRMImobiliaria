package com.crmimobiliario.presentation.pipeline;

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
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cobre o critério de "pronto" da Fase 3: um lead novo é distribuído
 * automaticamente conforme a regra ativa, e um cartão pode ser movido entre
 * etapas do pipeline — além da configuração das etapas em si e do
 * isolamento entre tenants nas novas entidades (pipeline_stages,
 * distribution_rules).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PipelineFlowTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void novoTenantJaNasceComEtapasPadraoENovoLeadEntraNaEtapaPadrao() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Pipe " + suffix, "admin.pipe." + suffix + "@example.com");

        JsonNode stages = objectMapper.readTree(get("/api/v1/pipeline/stages", token).body());
        assertThat(stages).hasSize(6);
        assertThat(stages.get(0).get("name").asText()).isEqualTo("Novo");
        assertThat(stages.get(0).get("isDefault").asBoolean()).isTrue();
        String defaultStageId = stages.get(0).get("id").asText();

        JsonNode lead = createLead(token, "Lead Pipeline " + suffix, null);
        assertThat(lead.get("pipelineStageId").asText()).isEqualTo(defaultStageId);
    }

    @Test
    void cartaoPodeSerArrastadoEntreEtapasESincronizaStatusDeGanhoPerdido() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Drag " + suffix, "admin.drag." + suffix + "@example.com");

        JsonNode stages = objectMapper.readTree(get("/api/v1/pipeline/stages", token).body());
        String wonStageId = findStageByName(stages, "Ganho");

        JsonNode lead = createLead(token, "Lead Drag " + suffix, null);
        String leadId = lead.get("id").asText();

        HttpResponse<String> moveResponse = patch("/api/v1/leads/" + leadId + "/stage", token,
                Map.of("stageId", wonStageId, "position", 0));
        assertThat(moveResponse.statusCode()).isEqualTo(200);

        JsonNode moved = objectMapper.readTree(moveResponse.body());
        assertThat(moved.get("pipelineStageId").asText()).isEqualTo(wonStageId);
        assertThat(moved.get("status").asText()).isEqualTo("WON");

        JsonNode detail = objectMapper.readTree(get("/api/v1/leads/" + leadId, token).body());
        boolean hasStageChanged = false;
        for (JsonNode activity : detail.get("activities")) {
            if (activity.get("type").asText().equals("STAGE_CHANGED")) {
                hasStageChanged = true;
            }
        }
        assertThat(hasStageChanged).isTrue();
    }

    @Test
    void leadNovoEDistribuidoAutomaticamenteConformeRegraAtivaDeMenorQuantidade() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Dist " + suffix, "admin.dist." + suffix + "@example.com");

        String agentId = createAgent(token, "agente." + suffix + "@example.com", suffix);

        HttpResponse<String> ruleResponse = post("/api/v1/pipeline/distribution-rules", token, Map.of(
                "name", "Round robin geral",
                "strategy", "LEAST_LEADS",
                "active", true));
        assertThat(ruleResponse.statusCode()).isEqualTo(201);

        JsonNode lead = createLead(token, "Lead Distribuído " + suffix, null);
        assertThat(lead.get("responsible")).isNotNull();
        assertThat(lead.get("responsible").get("id").asText()).isEqualTo(agentId);

        JsonNode detail = objectMapper.readTree(get("/api/v1/leads/" + lead.get("id").asText(), token).body());
        boolean hasAutoAssigned = false;
        for (JsonNode activity : detail.get("activities")) {
            if (activity.get("type").asText().equals("AUTO_ASSIGNED")) {
                hasAutoAssigned = true;
            }
        }
        assertThat(hasAutoAssigned).isTrue();
    }

    @Test
    void regraComFiltroDeCidadeSoDistribuiParaCorretorDaMesmaCidade() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Cidade " + suffix, "admin.cidade." + suffix + "@example.com");

        createAgentInCity(token, "agente.sp." + suffix + "@example.com", suffix + "SP", "São Paulo");
        String agentRjId = createAgentInCity(token, "agente.rj." + suffix + "@example.com", suffix + "RJ", "Rio de Janeiro");

        HttpResponse<String> ruleResponse = post("/api/v1/pipeline/distribution-rules", token, Map.of(
                "name", "Regra por cidade",
                "strategy", "ROUND_ROBIN",
                "active", true,
                "requireCityMatch", true));
        assertThat(ruleResponse.statusCode()).isEqualTo(201);

        JsonNode lead = createLead(token, "Lead RJ " + suffix, "Rio de Janeiro");
        assertThat(lead.get("responsible").get("id").asText()).isEqualTo(agentRjId);
    }

    @Test
    void doisTenantsNaoEnxergamEtapasNemRegrasUmDoOutro() throws Exception {
        String suffix = uniqueSuffix();
        String tokenA = registerTenant("Imobiliária Iso A " + suffix, "admin.pipeisoa." + suffix + "@example.com");
        String tokenB = registerTenant("Imobiliária Iso B " + suffix, "admin.pipeisob." + suffix + "@example.com");

        post("/api/v1/pipeline/distribution-rules", tokenA, Map.of(
                "name", "Regra privada A", "strategy", "ROUND_ROBIN", "active", true));

        JsonNode rulesForB = objectMapper.readTree(get("/api/v1/pipeline/distribution-rules", tokenB).body());
        assertThat(rulesForB).isEmpty();

        JsonNode stagesA = objectMapper.readTree(get("/api/v1/pipeline/stages", tokenA).body());
        JsonNode stagesB = objectMapper.readTree(get("/api/v1/pipeline/stages", tokenB).body());
        List<String> idsA = new java.util.ArrayList<>();
        stagesA.forEach(s -> idsA.add(s.get("id").asText()));
        List<String> idsB = new java.util.ArrayList<>();
        stagesB.forEach(s -> idsB.add(s.get("id").asText()));
        assertThat(idsA).doesNotContainAnyElementsOf(idsB);
    }

    private String findStageByName(JsonNode stages, String name) {
        for (JsonNode stage : stages) {
            if (stage.get("name").asText().equals(name)) {
                return stage.get("id").asText();
            }
        }
        throw new IllegalStateException("Etapa não encontrada: " + name);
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

    private String createAgent(String token, String email, String suffix) throws Exception {
        HttpResponse<String> response = post("/api/v1/users", token, Map.of(
                "name", "Corretor " + suffix,
                "email", email,
                "initialPassword", "senhaSegura123",
                "role", "AGENT"));
        assertThat(response.statusCode()).isEqualTo(201);
        return objectMapper.readTree(response.body()).get("id").asText();
    }

    private String createAgentInCity(String token, String email, String suffix, String city) throws Exception {
        HttpResponse<String> response = post("/api/v1/users", token, Map.of(
                "name", "Corretor " + suffix,
                "email", email,
                "initialPassword", "senhaSegura123",
                "role", "AGENT",
                "city", city));
        assertThat(response.statusCode()).isEqualTo(201);
        return objectMapper.readTree(response.body()).get("id").asText();
    }

    private JsonNode createLead(String token, String name, String city) throws Exception {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("name", name);
        body.put("source", "SITE");
        if (city != null) {
            body.put("city", city);
        }
        HttpResponse<String> response = post("/api/v1/leads", token, body);
        assertThat(response.statusCode()).isEqualTo(201);
        return objectMapper.readTree(response.body());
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
