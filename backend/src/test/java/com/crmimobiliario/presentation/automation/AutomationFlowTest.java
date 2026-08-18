package com.crmimobiliario.presentation.automation;

import com.crmimobiliario.jobs.AutomationResumeJob;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cobre o critério de "pronto" da Fase 10 (parte 1 — motor + API, sem editor
 * visual ainda): um fluxo criado via API executa de ponta a ponta quando o
 * gatilho configurado dispara, e a execução fica auditável (status + steps
 * por node percorrido). Cobre também a ação "esperar tempo" com retomada, e
 * o isolamento entre tenants.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AutomationFlowTest {

    @LocalServerPort
    private int port;

    @Autowired
    private AutomationResumeJob automationResumeJob;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void fluxoComCondicaoSatisfeitaExecutaAcaoEFicaAuditavel() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Automação " + suffix, "admin.auto." + suffix + "@example.com");
        String agentId = createAgent(token, "agente.auto." + suffix + "@example.com");

        String flowId = createAndActivateFlow(token, conditionFlowDefinition(agentId));

        JsonNode lead = createLead(token, "Lead Automação " + suffix, "SITE");
        String leadId = lead.get("id").asText();

        JsonNode execution = waitForExecution(flowId, token);
        assertThat(execution.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(execution.get("entityId").asText()).isEqualTo(leadId);

        boolean hasConditionStep = false;
        boolean hasActionStep = false;
        for (JsonNode step : execution.get("steps")) {
            assertThat(step.get("status").asText()).isEqualTo("COMPLETED");
            if ("CONDITION".equals(step.get("nodeType").asText())) hasConditionStep = true;
            if ("ACTION".equals(step.get("nodeType").asText())) hasActionStep = true;
        }
        assertThat(hasConditionStep).isTrue();
        assertThat(hasActionStep).isTrue();

        JsonNode tasks = objectMapper.readTree(get("/api/v1/tasks?leadId=" + leadId, token).body());
        assertThat(tasks).hasSize(1);
        assertThat(tasks.get(0).get("title").asText()).isEqualTo("Ligar para o lead");
        assertThat(tasks.get(0).get("assignedTo").get("id").asText()).isEqualTo(agentId);
    }

    @Test
    void condicaoNaoSatisfeitaNaoExecutaAAcao() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Automação Neg " + suffix, "admin.autoneg." + suffix + "@example.com");
        String agentId = createAgent(token, "agente.autoneg." + suffix + "@example.com");

        String flowId = createAndActivateFlow(token, conditionFlowDefinition(agentId));

        JsonNode lead = createLead(token, "Lead Automação Neg " + suffix, "REFERRAL");
        String leadId = lead.get("id").asText();

        JsonNode execution = waitForExecution(flowId, token);
        assertThat(execution.get("status").asText()).isEqualTo("COMPLETED");

        boolean hasActionStep = false;
        for (JsonNode step : execution.get("steps")) {
            if ("ACTION".equals(step.get("nodeType").asText())) hasActionStep = true;
        }
        assertThat(hasActionStep).isFalse();

        JsonNode tasks = objectMapper.readTree(get("/api/v1/tasks?leadId=" + leadId, token).body());
        assertThat(tasks).isEmpty();
    }

    @Test
    void acaoEsperarTempoSuspendeEJobDeRetomadaConcluiAExecucao() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Automação Wait " + suffix, "admin.autowait." + suffix + "@example.com");
        String agentId = createAgent(token, "agente.autowait." + suffix + "@example.com");

        String flowId = createAndActivateFlow(token, waitFlowDefinition(agentId));

        JsonNode lead = createLead(token, "Lead Automação Wait " + suffix, "SITE");
        String leadId = lead.get("id").asText();

        JsonNode waiting = waitForExecutionStatus(flowId, token, "WAITING");
        assertThat(waiting.get("currentNodeId").asText()).isEqualTo("w1");

        Thread.sleep(1500); // maior que os 1s configurados no node WAIT do fluxo
        automationResumeJob.run();

        JsonNode completed = waitForExecutionStatus(flowId, token, "COMPLETED");
        assertThat(completed.get("id").asText()).isEqualTo(waiting.get("id").asText());

        JsonNode tasks = objectMapper.readTree(get("/api/v1/tasks?leadId=" + leadId, token).body());
        assertThat(tasks).hasSize(1);
    }

    @Test
    void doisTenantsNaoEnxergamFluxosNemExecucoesUmDoOutro() throws Exception {
        String suffix = uniqueSuffix();
        String tokenA = registerTenant("Imobiliária Automação Iso A " + suffix, "admin.autoisoa." + suffix + "@example.com");
        String tokenB = registerTenant("Imobiliária Automação Iso B " + suffix, "admin.autoisob." + suffix + "@example.com");
        String agentIdA = createAgent(tokenA, "agente.autoisoa." + suffix + "@example.com");

        String flowIdA = createAndActivateFlow(tokenA, conditionFlowDefinition(agentIdA));
        createLead(tokenA, "Lead Iso A " + suffix, "SITE");
        waitForExecution(flowIdA, tokenA);

        JsonNode flowsForB = objectMapper.readTree(get("/api/v1/automations", tokenB).body());
        assertThat(flowsForB).isEmpty();

        HttpResponse<String> getFlowFromB = get("/api/v1/automations/" + flowIdA, tokenB);
        assertThat(getFlowFromB.statusCode()).isEqualTo(404);
    }

    private String conditionFlowDefinition(String agentId) {
        return """
                {
                  "nodes": [
                    {"id": "t1", "type": "TRIGGER", "kind": "LEAD_CREATED", "config": {}},
                    {"id": "c1", "type": "CONDITION", "config": {"field": "source", "operator": "EQUALS", "value": "SITE"}},
                    {"id": "a1", "type": "ACTION", "kind": "CREATE_TASK", "config": {"title": "Ligar para o lead", "assignedUserId": "%s"}}
                  ],
                  "edges": [
                    {"id": "e1", "source": "t1", "target": "c1"},
                    {"id": "e2", "source": "c1", "target": "a1", "sourceHandle": "true"}
                  ]
                }
                """.formatted(agentId);
    }

    private String waitFlowDefinition(String agentId) {
        return """
                {
                  "nodes": [
                    {"id": "t1", "type": "TRIGGER", "kind": "LEAD_CREATED", "config": {}},
                    {"id": "w1", "type": "ACTION", "kind": "WAIT", "config": {"seconds": 1}},
                    {"id": "a1", "type": "ACTION", "kind": "CREATE_TASK", "config": {"title": "Follow-up pós-espera", "assignedUserId": "%s"}}
                  ],
                  "edges": [
                    {"id": "e1", "source": "t1", "target": "w1"},
                    {"id": "e2", "source": "w1", "target": "a1"}
                  ]
                }
                """.formatted(agentId);
    }

    private String createAndActivateFlow(String token, String definition) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("name", "Fluxo de teste");
        body.put("triggerType", "LEAD_CREATED");
        body.put("definition", definition);
        HttpResponse<String> createResponse = post("/api/v1/automations", token, body);
        assertThat(createResponse.statusCode()).isEqualTo(201);
        String flowId = objectMapper.readTree(createResponse.body()).get("id").asText();

        HttpResponse<String> activateResponse = post("/api/v1/automations/" + flowId + "/activate", token, Map.of());
        assertThat(activateResponse.statusCode()).isEqualTo(200);
        return flowId;
    }

    private JsonNode waitForExecution(String flowId, String token) throws Exception {
        for (int i = 0; i < 50; i++) {
            JsonNode executions = objectMapper.readTree(get("/api/v1/automations/" + flowId + "/executions", token).body());
            if (executions.size() > 0 && !"RUNNING".equals(executions.get(0).get("status").asText())) {
                return executions.get(0);
            }
            Thread.sleep(200);
        }
        throw new AssertionError("Timeout esperando execução do fluxo " + flowId);
    }

    private JsonNode waitForExecutionStatus(String flowId, String token, String status) throws Exception {
        for (int i = 0; i < 50; i++) {
            JsonNode executions = objectMapper.readTree(get("/api/v1/automations/" + flowId + "/executions", token).body());
            if (executions.size() > 0 && status.equals(executions.get(0).get("status").asText())) {
                return executions.get(0);
            }
            Thread.sleep(200);
        }
        throw new AssertionError("Timeout esperando execução do fluxo " + flowId + " com status " + status);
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

    private JsonNode createLead(String token, String name, String source) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("source", source);
        body.put("phone", "5511988887777");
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

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private String uniqueSuffix() {
        return Long.toString(System.nanoTime());
    }
}
