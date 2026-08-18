package com.crmimobiliario.presentation.auth;

import com.crmimobiliario.application.auth.LoginResponse;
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
 * Prova de ponta a ponta dos critérios de "pronto" da Fase 1: dois tenants
 * isolados entre si e uma matriz de permissões que de fato bloqueia ações
 * não autorizadas.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthFlowTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void doisTenantsNaoEnxergamUsuariosUmDoOutro() throws Exception {
        String suffix = uniqueSuffix();

        LoginResponse tenantA = registerTenant("Imobiliária A " + suffix, "Admin A", "admin.a." + suffix + "@example.com");
        LoginResponse tenantB = registerTenant("Imobiliária B " + suffix, "Admin B", "admin.b." + suffix + "@example.com");

        HttpResponse<String> usersOfA = get("/api/v1/users", tenantA.accessToken());
        HttpResponse<String> usersOfB = get("/api/v1/users", tenantB.accessToken());

        assertThat(usersOfA.statusCode()).isEqualTo(200);
        assertThat(usersOfA.body()).contains(tenantA.user().email());
        assertThat(usersOfA.body()).doesNotContain(tenantB.user().email());

        assertThat(usersOfB.statusCode()).isEqualTo(200);
        assertThat(usersOfB.body()).contains(tenantB.user().email());
        assertThat(usersOfB.body()).doesNotContain(tenantA.user().email());
    }

    @Test
    void corretorSemPermissaoNaoConsegueCriarUsuarioMasAdminConsegue() throws Exception {
        String suffix = uniqueSuffix();
        LoginResponse admin = registerTenant("Imobiliária C " + suffix, "Admin C", "admin.c." + suffix + "@example.com");

        String agentEmail = "agent." + suffix + "@example.com";
        HttpResponse<String> createAgent = post("/api/v1/users", admin.accessToken(), Map.of(
                "name", "Corretor Teste",
                "email", agentEmail,
                "initialPassword", "senhaSegura123",
                "role", "AGENT"));
        assertThat(createAgent.statusCode()).isEqualTo(201);

        LoginResponse agentSession = login(agentEmail, "senhaSegura123");

        HttpResponse<String> agentTriesToCreateUser = post("/api/v1/users", agentSession.accessToken(), Map.of(
                "name", "Outro Usuário",
                "email", "outro." + suffix + "@example.com",
                "initialPassword", "senhaSegura123",
                "role", "AGENT"));
        assertThat(agentTriesToCreateUser.statusCode()).isEqualTo(403);

        HttpResponse<String> adminCreatesAnother = post("/api/v1/users", admin.accessToken(), Map.of(
                "name", "Outro Usuário",
                "email", "outro." + suffix + "@example.com",
                "initialPassword", "senhaSegura123",
                "role", "AGENT"));
        assertThat(adminCreatesAnother.statusCode()).isEqualTo(201);
    }

    @Test
    void loginComSenhaErradaRetorna401() throws Exception {
        String suffix = uniqueSuffix();
        LoginResponse admin = registerTenant("Imobiliária D " + suffix, "Admin D", "admin.d." + suffix + "@example.com");

        HttpResponse<String> response = post("/api/v1/auth/login", null, Map.of(
                "email", admin.user().email(),
                "password", "senhaErrada"));

        assertThat(response.statusCode()).isEqualTo(401);
    }

    private LoginResponse registerTenant(String tenantName, String adminName, String adminEmail) throws Exception {
        HttpResponse<String> response = post("/api/v1/auth/register-tenant", null, Map.of(
                "tenantName", tenantName,
                "adminName", adminName,
                "adminEmail", adminEmail,
                "adminPassword", "senhaSegura123"));
        assertThat(response.statusCode()).isEqualTo(200);
        return objectMapper.readValue(response.body(), LoginResponse.class);
    }

    private LoginResponse login(String email, String password) throws Exception {
        HttpResponse<String> response = post("/api/v1/auth/login", null, Map.of(
                "email", email,
                "password", password));
        assertThat(response.statusCode()).isEqualTo(200);
        return objectMapper.readValue(response.body(), LoginResponse.class);
    }

    private HttpResponse<String> get(String path, String bearerToken) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path)).GET();
        if (bearerToken != null) {
            builder.header("Authorization", "Bearer " + bearerToken);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String bearerToken, Object body) throws Exception {
        String json = objectMapper.writeValueAsString(body);
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        if (bearerToken != null) {
            builder.header("Authorization", "Bearer " + bearerToken);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private String uniqueSuffix() {
        return Long.toString(System.nanoTime());
    }
}
