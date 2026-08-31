package com.crmimobiliario.security;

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
 * Critério de pronto: "Redis fora do ar → app continua respondendo (fallback
 * in-memory), com log de aviso". Aponta para uma porta Redis inexistente
 * (nada escuta na porta 1 — conexão recusada, rápido o bastante para não
 * travar o teste) para forçar toda chamada ao Redis dentro de
 * {@code RateLimiterService} a falhar, sem quebrar a aplicação: o mesmo
 * cenário de login 6x se comporta de forma idêntica ao caminho feliz (ver
 * {@link LoginRateLimitFlowTest}), só que sustentado pelo contador em
 * memória — nunca um 500.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "app.rate-limit.enabled=true",
                "spring.data.redis.port=1",
                "spring.data.redis.timeout=1s"
        })
class RedisDownRateLimitFlowTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void comRedisIndisponivelFallbackEmMemoriaAindaBarraSextaTentativaDeLogin() throws Exception {
        String suffix = uniqueSuffix();
        String email = "login.redisdown." + suffix + "@example.com";
        registerTenant("Imobiliária Redis Down " + suffix, email);

        for (int attempt = 1; attempt <= 5; attempt++) {
            HttpResponse<String> response = login(email, "senhaErrada");
            // O ponto central deste teste: nunca 500, mesmo com o Redis
            // inalcançável — o fallback em memória sustenta o comportamento
            // normal (401 de credencial errada, não erro interno).
            assertThat(response.statusCode()).as("tentativa %d", attempt).isEqualTo(401);
        }

        HttpResponse<String> sixthAttempt = login(email, "senhaErrada");
        assertThat(sixthAttempt.statusCode()).isEqualTo(429);
        assertThat(sixthAttempt.headers().firstValue("Retry-After")).isPresent();
    }

    private void registerTenant(String tenantName, String email) throws Exception {
        HttpResponse<String> response = post("/api/v1/auth/register-tenant", Map.of(
                "tenantName", tenantName,
                "adminName", "Admin",
                "adminEmail", email,
                "adminPassword", "senhaSegura123"));
        assertThat(response.statusCode()).isEqualTo(200);
    }

    private HttpResponse<String> login(String email, String password) throws Exception {
        return post("/api/v1/auth/login", Map.of("email", email, "password", password));
    }

    private HttpResponse<String> post(String path, Object body) throws Exception {
        String json = objectMapper.writeValueAsString(body);
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private String uniqueSuffix() {
        return Long.toString(System.nanoTime());
    }
}
