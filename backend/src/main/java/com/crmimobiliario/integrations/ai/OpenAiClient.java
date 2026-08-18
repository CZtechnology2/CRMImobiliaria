package com.crmimobiliario.integrations.ai;

import com.crmimobiliario.shared.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Implementação de {@link AiClient} sobre a API de Chat Completions da
 * OpenAI. Assim como o cliente do WPPConnect, lê a resposta via
 * {@link JsonNode} com fallback nulo em vez de DTOs rígidos — o payload é
 * simples e estável o bastante para isso, e evita ter que manter uma
 * hierarquia de records só para os campos que realmente usamos.
 */
@Component
@Slf4j
public class OpenAiClient implements AiClient {

    private final RestClient restClient;
    private final String model;
    private final String embeddingModel;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public OpenAiClient(
            @Value("${app.ai.openai.base-url}") String baseUrl,
            @Value("${app.ai.openai.api-key}") String apiKey,
            @Value("${app.ai.openai.model}") String model,
            @Value("${app.ai.openai.embedding-model}") String embeddingModel) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .build();
        this.model = model;
        this.embeddingModel = embeddingModel;
    }

    @Override
    public String complete(String systemPrompt, String userPrompt) {
        return contentOf(chat(systemPrompt, userPrompt, false));
    }

    @Override
    public JsonNode completeJson(String systemPrompt, String userPrompt) {
        String content = contentOf(chat(systemPrompt, userPrompt, true));
        if (content == null) {
            throw new BusinessException("A OpenAI não retornou conteúdo");
        }
        try {
            return objectMapper.readTree(content);
        } catch (RuntimeException ex) {
            throw new BusinessException("Resposta da OpenAI não é um JSON válido: " + ex.getMessage());
        }
    }

    @Override
    public float[] embed(String text) {
        Map<String, Object> body = Map.of("model", embeddingModel, "input", text);
        JsonNode response;
        try {
            response = restClient.post()
                    .uri("/v1/embeddings")
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException ex) {
            throw new BusinessException("Falha ao gerar embedding na OpenAI: " + ex.getMessage());
        }
        if (response == null) {
            throw new BusinessException("A OpenAI não retornou embedding");
        }
        JsonNode data = response.get("data");
        if (data == null || !data.isArray() || data.isEmpty()) {
            throw new BusinessException("Resposta de embedding da OpenAI sem dados");
        }
        JsonNode vectorNode = data.get(0).get("embedding");
        float[] vector = new float[vectorNode.size()];
        for (int i = 0; i < vectorNode.size(); i++) {
            vector[i] = (float) vectorNode.get(i).asDouble();
        }
        return vector;
    }

    private JsonNode chat(String systemPrompt, String userPrompt, boolean jsonMode) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)));
        if (jsonMode) {
            body.put("response_format", Map.of("type", "json_object"));
        }
        try {
            return restClient.post()
                    .uri("/v1/chat/completions")
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException ex) {
            throw new BusinessException("Falha ao comunicar com a OpenAI: " + ex.getMessage());
        }
    }

    private String contentOf(JsonNode response) {
        if (response == null) {
            return null;
        }
        JsonNode choices = response.get("choices");
        if (choices == null || !choices.isArray() || choices.isEmpty()) {
            return null;
        }
        JsonNode message = choices.get(0).get("message");
        if (message == null) {
            return null;
        }
        JsonNode content = message.get("content");
        return content != null && !content.isNull() ? content.asString() : null;
    }
}
