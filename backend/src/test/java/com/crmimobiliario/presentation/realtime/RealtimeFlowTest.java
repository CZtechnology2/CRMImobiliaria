package com.crmimobiliario.presentation.realtime;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cobre o critério de "pronto" da Fase 8: evento no backend aparece
 * instantaneamente no frontend sem refresh. Conecta um cliente STOMP de
 * verdade (não mockado) contra o servidor embarcado e verifica que ações via
 * REST (atribuir lead, mover etapa) chegam pelo WebSocket sem polling —
 * além do handshake recusar conexão sem JWT válido e da presença refletir
 * conectar/desconectar em tempo real.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RealtimeFlowTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void leadAtribuidoEntregaNotificacaoEmTempoRealParaOCorretor() throws Exception {
        String suffix = uniqueSuffix();
        String adminToken = registerTenant("Imobiliária Realtime " + suffix, "admin.rt." + suffix + "@example.com");
        String agentEmail = "agente.rt." + suffix + "@example.com";
        String agentId = createAgent(adminToken, "Corretor RT " + suffix, agentEmail);
        String agentToken = login(agentEmail, "senhaSegura123");

        BlockingQueue<String> notifications = new LinkedBlockingQueue<>();
        StompSession session = connect(agentToken);
        try {
            session.subscribe("/user/queue/notifications", textHandler(notifications));
            awaitSubscriptionActive();

            String leadId = createLead(adminToken, "Lead Realtime " + suffix);
            HttpResponse<String> assignResponse = post("/api/v1/leads/" + leadId + "/assign", adminToken, Map.of("userId", agentId));
            assertThat(assignResponse.statusCode()).isEqualTo(200);

            String received = notifications.poll(5, TimeUnit.SECONDS);
            assertThat(received).isNotNull();
            JsonNode notification = objectMapper.readTree(received);
            assertThat(notification.get("type").asText()).isEqualTo("NEW_LEAD_ASSIGNED");
            assertThat(notification.get("leadId").asText()).isEqualTo(leadId);
        } finally {
            session.disconnect();
        }
    }

    @Test
    void moverLeadDeEtapaTransmiteEventoNoTopicoDoTenantSemPolling() throws Exception {
        String suffix = uniqueSuffix();
        String adminToken = registerTenant("Imobiliária Pipeline RT " + suffix, "admin.piperrt." + suffix + "@example.com");
        String tenantId = fetchTenantId(adminToken);
        String leadId = createLead(adminToken, "Lead Pipeline RT " + suffix);
        String stageId = createStage(adminToken, "Etapa RT " + suffix);

        BlockingQueue<String> events = new LinkedBlockingQueue<>();
        StompSession session = connect(adminToken);
        try {
            session.subscribe("/topic/tenant." + tenantId + ".pipeline", textHandler(events));
            awaitSubscriptionActive();

            HttpResponse<String> moveResponse = patch("/api/v1/leads/" + leadId + "/stage", adminToken,
                    Map.of("stageId", stageId, "position", 0));
            assertThat(moveResponse.statusCode()).isEqualTo(200);

            String received = events.poll(5, TimeUnit.SECONDS);
            assertThat(received).isNotNull();
            JsonNode event = objectMapper.readTree(received);
            assertThat(event.get("type").asText()).isEqualTo("stage-changed");
            assertThat(event.get("leadId").asText()).isEqualTo(leadId);
        } finally {
            session.disconnect();
        }
    }

    @Test
    void presencaFicaOnlineAoConectarEVoltaOfflineAoDesconectar() throws Exception {
        String suffix = uniqueSuffix();
        String adminToken = registerTenant("Imobiliária Presença RT " + suffix, "admin.presrt." + suffix + "@example.com");
        String agentEmail = "agente.presrt." + suffix + "@example.com";
        String agentId = createAgent(adminToken, "Corretor Presença RT " + suffix, agentEmail);
        String agentToken = login(agentEmail, "senhaSegura123");

        StompSession session = connect(agentToken);
        assertThat(pollPresenceUntil(adminToken, agentId, true)).isTrue();

        session.disconnect();
        assertThat(pollPresenceUntil(adminToken, agentId, false)).isTrue();
    }

    @Test
    void conexaoStompSemTokenValidoENegada() throws Exception {
        CompletableFuture<Throwable> errorFuture = new CompletableFuture<>();
        WebSocketStompClient stompClient = buildStompClient();
        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer token-invalido-de-propósito");

        stompClient.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(), connectHeaders,
                new StompSessionHandlerAdapter() {
                    @Override
                    public void handleTransportError(StompSession session, Throwable exception) {
                        errorFuture.complete(exception);
                    }

                    @Override
                    public void handleException(StompSession session, StompCommand command, StompHeaders headers,
                                                 byte[] payload, Throwable exception) {
                        errorFuture.complete(exception);
                    }
                });

        Throwable error = errorFuture.get(5, TimeUnit.SECONDS);
        assertThat(error).isNotNull();
    }

    private boolean pollPresenceUntil(String adminToken, String userId, boolean shouldBeOnline) throws Exception {
        for (int i = 0; i < 25; i++) {
            JsonNode response = objectMapper.readTree(get("/api/v1/presence/online", adminToken).body());
            boolean online = false;
            for (JsonNode id : response.get("onlineUserIds")) {
                if (id.asText().equals(userId)) {
                    online = true;
                }
            }
            if (online == shouldBeOnline) {
                return true;
            }
            Thread.sleep(200);
        }
        return false;
    }

    private void awaitSubscriptionActive() throws InterruptedException {
        Thread.sleep(400);
    }

    private StompSession connect(String token) throws Exception {
        WebSocketStompClient stompClient = buildStompClient();
        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + token);
        return stompClient
                .connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(), connectHeaders, new StompSessionHandlerAdapter() {})
                .get(5, TimeUnit.SECONDS);
    }

    private WebSocketStompClient buildStompClient() {
        // Sem converter customizado: o payload chega como JSON (content-type
        // application/json) e o StringMessageConverter padrão só aceita
        // text/plain — pedir byte[] evita essa checagem de mime type e deixa
        // a decodificação para texto por nossa conta em textHandler().
        return new WebSocketStompClient(new StandardWebSocketClient());
    }

    private StompFrameHandler textHandler(BlockingQueue<String> queue) {
        return new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return byte[].class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                queue.add(new String((byte[]) payload, StandardCharsets.UTF_8));
            }
        };
    }

    private String fetchTenantId(String token) throws Exception {
        return objectMapper.readTree(get("/api/v1/auth/me", token).body()).get("tenantId").asText();
    }

    private String createStage(String token, String name) throws Exception {
        HttpResponse<String> response = post("/api/v1/pipeline/stages", token, Map.of("name", name));
        assertThat(response.statusCode()).isEqualTo(201);
        return objectMapper.readTree(response.body()).get("id").asText();
    }

    private String createAgent(String token, String name, String email) throws Exception {
        HttpResponse<String> response = post("/api/v1/users", token,
                Map.of("name", name, "email", email, "initialPassword", "senhaSegura123", "role", "AGENT"));
        assertThat(response.statusCode()).isEqualTo(201);
        return objectMapper.readTree(response.body()).get("id").asText();
    }

    private String login(String email, String password) throws Exception {
        HttpResponse<String> response = post("/api/v1/auth/login", null, Map.of("email", email, "password", password));
        assertThat(response.statusCode()).isEqualTo(200);
        return objectMapper.readTree(response.body()).get("accessToken").asText();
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
