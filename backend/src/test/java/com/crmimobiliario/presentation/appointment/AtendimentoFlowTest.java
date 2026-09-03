package com.crmimobiliario.presentation.appointment;

import com.crmimobiliario.jobs.AppointmentReminderJob;
import com.crmimobiliario.jobs.FollowUpAlertJob;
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
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cobre o critério de "pronto" da Fase 6: um corretor agenda uma visita,
 * recebe o lembrete (via job agendado), registra o resultado e tudo fica
 * refletido na timeline do lead — além de tarefas com checklist, chat interno
 * entre corretores, alerta de follow-up vencido e o feed .ics público de
 * assinatura de agenda.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AtendimentoFlowTest {

    @LocalServerPort
    private int port;

    @Autowired
    private AppointmentReminderJob appointmentReminderJob;

    @Autowired
    private FollowUpAlertJob followUpAlertJob;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void corretorAgendaVisitaRecebeLembreteERegistraResultadoNaTimeline() throws Exception {
        String suffix = uniqueSuffix();
        JsonNode session = registerTenant("Imobiliária Agenda " + suffix, "admin.agenda." + suffix + "@example.com");
        String token = session.get("accessToken").asText();
        String leadId = createLead(token, "Lead Agenda " + suffix);

        Map<String, Object> body = new HashMap<>();
        body.put("type", "VISITA");
        body.put("title", "Visita ao apartamento");
        body.put("startAt", Instant.now().plusSeconds(600).toString());
        body.put("leadId", leadId);
        body.put("reminderMinutesBefore", 15);

        HttpResponse<String> createResponse = post("/api/v1/appointments", token, body);
        assertThat(createResponse.statusCode()).isEqualTo(201);
        JsonNode appointment = objectMapper.readTree(createResponse.body());
        String appointmentId = appointment.get("id").asText();
        assertThat(appointment.get("status").asText()).isEqualTo("SCHEDULED");

        appointmentReminderJob.run();

        JsonNode notifications = objectMapper.readTree(get("/api/v1/notifications", token).body());
        assertThat(anyMatches(notifications, n -> n.get("type").asText().equals("APPOINTMENT_REMINDER")
                && n.get("appointmentId").asText().equals(appointmentId))).isTrue();

        HttpResponse<String> completeResponse = post("/api/v1/appointments/" + appointmentId + "/complete", token,
                Map.of("outcome", "Cliente aprovou a visita e vai enviar proposta"));
        assertThat(completeResponse.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(completeResponse.body()).get("status").asText()).isEqualTo("COMPLETED");

        JsonNode leadDetail = objectMapper.readTree(get("/api/v1/leads/" + leadId, token).body());
        List<String> activityTypes = new ArrayList<>();
        leadDetail.get("activities").forEach(a -> activityTypes.add(a.get("type").asText()));
        assertThat(activityTypes).contains("APPOINTMENT_SCHEDULED", "APPOINTMENT_COMPLETED");
    }

    @Test
    void tarefaComChecklistConcluidaApareceNaTimelineDoLead() throws Exception {
        String suffix = uniqueSuffix();
        JsonNode session = registerTenant("Imobiliária Tarefa " + suffix, "admin.tarefa." + suffix + "@example.com");
        String token = session.get("accessToken").asText();
        String leadId = createLead(token, "Lead Tarefa " + suffix);

        Map<String, Object> body = new HashMap<>();
        body.put("title", "Enviar contrato");
        body.put("dueAt", Instant.now().plusSeconds(3600).toString());
        body.put("leadId", leadId);
        body.put("checklistItems", List.of("Revisar cláusulas", "Assinar e enviar"));

        HttpResponse<String> createResponse = post("/api/v1/tasks", token, body);
        assertThat(createResponse.statusCode()).isEqualTo(201);
        JsonNode task = objectMapper.readTree(createResponse.body());
        String taskId = task.get("id").asText();
        assertThat(task.get("checklist")).hasSize(2);
        String firstItemId = task.get("checklist").get(0).get("id").asText();

        HttpResponse<String> toggleResponse = post("/api/v1/tasks/" + taskId + "/checklist/" + firstItemId + "/toggle", token, Map.of());
        assertThat(toggleResponse.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(toggleResponse.body()).get("checklist").get(0).get("done").asBoolean()).isTrue();

        HttpResponse<String> completeResponse = post("/api/v1/tasks/" + taskId + "/complete", token, Map.of());
        assertThat(completeResponse.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(completeResponse.body()).get("status").asText()).isEqualTo("DONE");

        JsonNode leadDetail = objectMapper.readTree(get("/api/v1/leads/" + leadId, token).body());
        List<String> activityTypes = new ArrayList<>();
        leadDetail.get("activities").forEach(a -> activityTypes.add(a.get("type").asText()));
        assertThat(activityTypes).contains("TASK_CREATED", "TASK_COMPLETED");
    }

    @Test
    void doisCorretoresTrocamMensagensNoChatInterno() throws Exception {
        String suffix = uniqueSuffix();
        JsonNode session = registerTenant("Imobiliária Chat " + suffix, "admin.chat." + suffix + "@example.com");
        String adminToken = session.get("accessToken").asText();

        String secondEmail = "corretor.dois." + suffix + "@example.com";
        Map<String, Object> userBody = Map.of(
                "name", "Corretor Dois",
                "email", secondEmail,
                "initialPassword", "senhaSegura123",
                "role", "AGENT");
        HttpResponse<String> userResponse = post("/api/v1/users", adminToken, userBody);
        assertThat(userResponse.statusCode()).isEqualTo(201);
        String secondUserId = objectMapper.readTree(userResponse.body()).get("id").asText();

        HttpResponse<String> loginResponse = post("/api/v1/auth/login", null,
                Map.of("email", secondEmail, "password", "senhaSegura123"));
        assertThat(loginResponse.statusCode()).isEqualTo(200);
        String secondToken = objectMapper.readTree(loginResponse.body()).get("accessToken").asText();

        HttpResponse<String> conversationResponse = post("/api/v1/chat/conversations", adminToken,
                Map.of("participantUserIds", List.of(secondUserId)));
        assertThat(conversationResponse.statusCode()).isEqualTo(201);
        JsonNode conversation = objectMapper.readTree(conversationResponse.body());
        String conversationId = conversation.get("id").asText();
        assertThat(conversation.get("type").asText()).isEqualTo("DIRECT");

        HttpResponse<String> messageResponse = post("/api/v1/chat/conversations/" + conversationId + "/messages",
                adminToken, Map.of("content", "Ola, bom dia!"));
        assertThat(messageResponse.statusCode()).isEqualTo(201);

        JsonNode conversationsForSecond = objectMapper.readTree(get("/api/v1/chat/conversations", secondToken).body());
        assertThat(conversationsForSecond).hasSize(1);
        assertThat(conversationsForSecond.get(0).get("unreadCount").asLong()).isEqualTo(1);

        JsonNode messages = objectMapper.readTree(get("/api/v1/chat/conversations/" + conversationId + "/messages", secondToken).body());
        assertThat(messages).hasSize(1);
        assertThat(messages.get(0).get("content").asText()).isEqualTo("Ola, bom dia!");

        HttpResponse<String> readResponse = post("/api/v1/chat/conversations/" + conversationId + "/read", secondToken, Map.of());
        assertThat(readResponse.statusCode()).isEqualTo(204);

        JsonNode conversationsAfterRead = objectMapper.readTree(get("/api/v1/chat/conversations", secondToken).body());
        assertThat(conversationsAfterRead.get(0).get("unreadCount").asLong()).isEqualTo(0);
    }

    @Test
    void jobDeFollowUpCriaAlertaParaLeadComContatoAtrasado() throws Exception {
        String suffix = uniqueSuffix();
        JsonNode session = registerTenant("Imobiliária FollowUp " + suffix, "admin.followup." + suffix + "@example.com");
        String token = session.get("accessToken").asText();
        String userId = session.get("user").get("id").asText();
        String leadId = createLead(token, "Lead Atrasado " + suffix);

        Map<String, Object> updateBody = new HashMap<>();
        updateBody.put("name", "Lead Atrasado " + suffix);
        updateBody.put("source", "SITE");
        updateBody.put("responsibleUserId", userId);
        updateBody.put("nextContactAt", Instant.now().minusSeconds(3600).toString());
        HttpResponse<String> updateResponse = put("/api/v1/leads/" + leadId, token, updateBody);
        assertThat(updateResponse.statusCode()).isEqualTo(200);

        followUpAlertJob.run();

        JsonNode notifications = objectMapper.readTree(get("/api/v1/notifications", token).body());
        assertThat(anyMatches(notifications, n -> n.get("type").asText().equals("FOLLOWUP_DUE")
                && n.get("leadId").asText().equals(leadId))).isTrue();
    }

    @Test
    void feedIcsPublicoRetornaCompromissosDoUsuarioAssinante() throws Exception {
        String suffix = uniqueSuffix();
        JsonNode session = registerTenant("Imobiliária Ics " + suffix, "admin.ics." + suffix + "@example.com");
        String token = session.get("accessToken").asText();
        String calendarToken = session.get("user").get("calendarToken").asText();
        assertThat(calendarToken).isNotBlank();

        Map<String, Object> body = new HashMap<>();
        body.put("type", "REUNIAO");
        body.put("title", "Reuniao de alinhamento " + suffix);
        body.put("startAt", Instant.now().plusSeconds(3600).toString());
        assertThat(post("/api/v1/appointments", token, body).statusCode()).isEqualTo(201);

        HttpResponse<String> icsResponse = get("/api/v1/appointments/calendar/" + calendarToken + ".ics", null);
        assertThat(icsResponse.statusCode()).isEqualTo(200);
        assertThat(icsResponse.body()).contains("BEGIN:VCALENDAR");
        assertThat(icsResponse.body()).contains("Reuniao de alinhamento " + suffix);
    }

    private boolean anyMatches(JsonNode array, java.util.function.Predicate<JsonNode> predicate) {
        for (JsonNode node : array) {
            if (predicate.test(node)) {
                return true;
            }
        }
        return false;
    }

    private JsonNode registerTenant(String tenantName, String email) throws Exception {
        HttpResponse<String> response = post("/api/v1/auth/register-tenant", null, Map.of(
                "tenantName", tenantName,
                "adminName", "Admin",
                "adminEmail", email,
                "adminPassword", "senhaSegura123"));
        assertThat(response.statusCode()).isEqualTo(200);
        return objectMapper.readTree(response.body());
    }

    private String createLead(String token, String name) throws Exception {
        HttpResponse<String> response = post("/api/v1/leads", token, Map.of("name", name, "source", "SITE"));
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
