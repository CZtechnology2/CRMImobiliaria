package com.crmimobiliario.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.Set;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Critério de pronto: "6ª tentativa de login no mesmo minuto retorna 429".
 * Rate limit vem desligado por padrão durante {@code mvn test} (ver
 * {@code app.rate-limit.enabled=false} no maven-surefire-plugin do pom.xml,
 * necessário porque toda a suíte de regressão chama login/register-tenant
 * dezenas de vezes a partir do mesmo IP de loopback) — esta classe reativa
 * explicitamente só para si, num contexto Spring próprio (propriedades
 * diferentes = contexto isolado, não compartilhado com o resto da suíte).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.rate-limit.enabled=true")
class LoginRateLimitFlowTest {

    @LocalServerPort
    private int port;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * O Redis é um processo externo compartilhado entre TODAS as classes de
     * teste (não é resetado entre contextos Spring diferentes) — sem isto,
     * uma chave "register-tenant-ip:<ip-de-loopback>" ou "login-ip:..."
     * deixada por outra classe de rate limit poderia contaminar esta.
     */
    @BeforeEach
    void limparEstadoDeRateLimitNoRedis() {
        Set<String> keys = redisTemplate.keys("ratelimit:*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    @Test
    void sextaTentativaDeLoginNoMesmoMinutoRetorna429ComRetryAfter() throws Exception {
        String suffix = uniqueSuffix();
        String email = "login.ratelimit." + suffix + "@example.com";
        registerTenant("Imobiliária Rate Limit " + suffix, email);

        // Padrão application.yml: 5 tentativas/min por IP. As 5 primeiras
        // (senha errada) devem passar pelo filtro e chegar ao AuthService,
        // que responde 401 — só a 6ª deve ser barrada antes disso, com 429.
        for (int attempt = 1; attempt <= 5; attempt++) {
            HttpResponse<String> response = login(email, "senhaErrada");
            assertThat(response.statusCode()).as("tentativa %d", attempt).isEqualTo(401);
        }

        HttpResponse<String> sixthAttempt = login(email, "senhaErrada");
        assertThat(sixthAttempt.statusCode()).isEqualTo(429);
        assertThat(sixthAttempt.headers().firstValue("Retry-After")).isPresent();
        assertThat(Long.parseLong(sixthAttempt.headers().firstValue("Retry-After").orElseThrow())).isGreaterThan(0);
        assertThat(sixthAttempt.body()).contains("\"status\":429");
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
