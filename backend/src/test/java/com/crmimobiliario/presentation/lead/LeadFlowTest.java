package com.crmimobiliario.presentation.lead;

import com.crmimobiliario.application.auth.LoginResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cobre o critério de "pronto" da Fase 2: um corretor consegue cadastrar
 * lead, vincular imóvel/cliente, anexar documento e ver histórico completo
 * — além de mesclagem de duplicados e isolamento entre tenants nas novas
 * entidades (clientes, imóveis, leads).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LeadFlowTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void corretorCadastraLeadVinculaEAnexaDocumentoEVeHistorico() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Lead " + suffix, "admin.lead." + suffix + "@example.com");

        String clientId = createClient(token, "Cliente " + suffix);
        String propertyId = createProperty(token, "Casa " + suffix);

        JsonNode lead = createLead(token, "Lead " + suffix, clientId, propertyId);
        String leadId = lead.get("id").asText();
        assertThat(lead.get("client").get("id").asText()).isEqualTo(clientId);
        assertThat(lead.get("property").get("id").asText()).isEqualTo(propertyId);

        HttpResponse<String> noteResponse = post("/api/v1/leads/" + leadId + "/notes", token,
                Map.of("content", "Cliente ligou interessado"));
        assertThat(noteResponse.statusCode()).isEqualTo(201);

        int attachmentStatus = postMultipart("/api/v1/leads/" + leadId + "/attachments", token,
                "contrato.pdf", "conteudo do documento".getBytes(StandardCharsets.UTF_8), "application/pdf");
        assertThat(attachmentStatus).isEqualTo(201);

        HttpResponse<String> detailResponse = get("/api/v1/leads/" + leadId, token);
        assertThat(detailResponse.statusCode()).isEqualTo(200);
        JsonNode detail = objectMapper.readTree(detailResponse.body());
        assertThat(detail.get("notes")).hasSize(1);
        assertThat(detail.get("attachments")).hasSize(1);
        assertThat(detail.get("activities").size()).isGreaterThanOrEqualTo(3); // CREATED + NOTE_ADDED + ATTACHMENT_ADDED
    }

    @Test
    void mesclaDoisLeadsDuplicados() throws Exception {
        String suffix = uniqueSuffix();
        String token = registerTenant("Imobiliária Merge " + suffix, "admin.merge." + suffix + "@example.com");

        JsonNode leadA = createLead(token, "Duplicado A " + suffix, null, null);
        JsonNode leadB = createLead(token, "Duplicado B " + suffix, null, null);
        String leadAId = leadA.get("id").asText();
        String leadBId = leadB.get("id").asText();

        post("/api/v1/leads/" + leadBId + "/notes", token, Map.of("content", "Nota do lead B"));

        HttpResponse<String> mergeResponse = post("/api/v1/leads/" + leadBId + "/merge/" + leadAId, token, Map.of());
        assertThat(mergeResponse.statusCode()).isEqualTo(200);

        JsonNode detailA = objectMapper.readTree(get("/api/v1/leads/" + leadAId, token).body());
        assertThat(detailA.get("notes")).hasSize(1);

        JsonNode detailB = objectMapper.readTree(get("/api/v1/leads/" + leadBId, token).body());
        assertThat(detailB.get("lead").get("status").asText()).isEqualTo("MERGED");
        assertThat(detailB.get("lead").get("mergedIntoId").asText()).isEqualTo(leadAId);
    }

    @Test
    void doisTenantsNaoEnxergamLeadsClientesEImoveisUmDoOutro() throws Exception {
        String suffix = uniqueSuffix();
        String tokenA = registerTenant("Imobiliária Iso A " + suffix, "admin.isoa." + suffix + "@example.com");
        String tokenB = registerTenant("Imobiliária Iso B " + suffix, "admin.isob." + suffix + "@example.com");

        createLead(tokenA, "Lead privado A " + suffix, null, null);
        createClient(tokenA, "Cliente privado A " + suffix);
        createProperty(tokenA, "Imóvel privado A " + suffix);

        HttpResponse<String> leadsForB = get("/api/v1/leads", tokenB);
        HttpResponse<String> clientsForB = get("/api/v1/clients", tokenB);
        HttpResponse<String> propertiesForB = get("/api/v1/properties", tokenB);

        assertThat(objectMapper.readTree(leadsForB.body())).isEmpty();
        assertThat(objectMapper.readTree(clientsForB.body())).isEmpty();
        assertThat(objectMapper.readTree(propertiesForB.body())).isEmpty();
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

    private String createClient(String token, String name) throws Exception {
        HttpResponse<String> response = post("/api/v1/clients", token, Map.of("name", name));
        assertThat(response.statusCode()).isEqualTo(201);
        return objectMapper.readTree(response.body()).get("id").asText();
    }

    private String createProperty(String token, String title) throws Exception {
        HttpResponse<String> response = post("/api/v1/properties", token, Map.of("title", title, "type", "APARTMENT"));
        assertThat(response.statusCode()).isEqualTo(201);
        return objectMapper.readTree(response.body()).get("id").asText();
    }

    private JsonNode createLead(String token, String name, String clientId, String propertyId) throws Exception {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("name", name);
        body.put("source", "SITE");
        if (clientId != null) body.put("clientId", clientId);
        if (propertyId != null) body.put("propertyId", propertyId);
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

    private int postMultipart(String path, String bearerToken, String fileName, byte[] content, String contentType) {
        ByteArrayResource resource = new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return fileName;
            }
        };

        MultiValueMap<String, Object> filePart = new LinkedMultiValueMap<>();
        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.parseMediaType(contentType));
        filePart.add("file", new HttpEntity<>(resource, fileHeaders));

        HttpHeaders requestHeaders = new HttpHeaders();
        requestHeaders.setBearerAuth(bearerToken);
        requestHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);

        try {
            var response = new RestTemplate().exchange(
                    baseUrl() + path, HttpMethod.POST, new HttpEntity<>(filePart, requestHeaders), String.class);
            return response.getStatusCode().value();
        } catch (HttpClientErrorException e) {
            return e.getStatusCode().value();
        }
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private String uniqueSuffix() {
        return Long.toString(System.nanoTime());
    }
}
