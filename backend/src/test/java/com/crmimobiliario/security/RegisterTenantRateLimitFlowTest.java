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
 * Critério de pronto: "Limites ajustáveis sem recompilar". Sobrescreve
 * {@code app.rate-limit.register-tenant.ip-limit} para 1 (bem abaixo do
 * padrão de produção, 3) só via propriedade — nenhuma classe Java muda, só a
 * configuração — e confirma que o filtro de fato aplica esse valor
 * configurado, não um número fixo hardcoded.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "app.rate-limit.enabled=true",
                "app.rate-limit.register-tenant.ip-limit=1",
                "app.rate-limit.register-tenant.ip-window-seconds=60"
        })
class RegisterTenantRateLimitFlowTest {

    @LocalServerPort
    private int port;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** Ver mesmo comentário em {@code LoginRateLimitFlowTest}. */
    @BeforeEach
    void limparEstadoDeRateLimitNoRedis() {
        Set<String> keys = redisTemplate.keys("ratelimit:*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    @Test
    void limiteConfiguradoParaUmPorMinutoBarraSegundoCadastroDoMesmoIp() throws Exception {
        String suffix = uniqueSuffix();

        HttpResponse<String> first = registerTenant("Imobiliária Config A " + suffix, "admin.cfg.a." + suffix + "@example.com");
        assertThat(first.statusCode()).isEqualTo(200);

        HttpResponse<String> second = registerTenant("Imobiliária Config B " + suffix, "admin.cfg.b." + suffix + "@example.com");
        assertThat(second.statusCode()).isEqualTo(429);
        assertThat(second.headers().firstValue("Retry-After")).isPresent();
    }

    private HttpResponse<String> registerTenant(String tenantName, String email) throws Exception {
        String json = objectMapper.writeValueAsString(Map.of(
                "tenantName", tenantName,
                "adminName", "Admin",
                "adminEmail", email,
                "adminPassword", "senhaSegura123"));
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + "/api/v1/auth/register-tenant"))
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
