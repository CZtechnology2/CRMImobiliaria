package com.crmimobiliario.application.ai;

import com.crmimobiliario.integrations.ai.AiClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Checagem manual, sob demanda, de que o provedor de IA configurado
 * (chave/URL/modelo) está respondendo de verdade. Não é um
 * Actuator HealthIndicator de propósito — aquilo é sondado automaticamente e
 * com frequência por infraestrutura, e cada chamada aqui custa uma requisição
 * real (paga) à OpenAI, então precisa ficar sob controle de quem está
 * validando manualmente, não em polling automático.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AiHealthService {

    private static final String SYSTEM_PROMPT = "Responda apenas com a palavra OK, sem mais nada.";
    private static final String USER_PROMPT = "ping";

    private final AiClient aiClient;

    @Value("${app.ai.openai.model}")
    private String model;

    public AiHealthResponse check() {
        long start = System.nanoTime();
        try {
            String response = aiClient.complete(SYSTEM_PROMPT, USER_PROMPT);
            long latencyMs = (System.nanoTime() - start) / 1_000_000;
            return new AiHealthResponse(true, latencyMs, model, response == null ? null : response.trim(), null);
        } catch (RuntimeException ex) {
            long latencyMs = (System.nanoTime() - start) / 1_000_000;
            log.warn("Checagem de saúde da IA falhou", ex);
            return new AiHealthResponse(false, latencyMs, model, null, ex.getMessage());
        }
    }
}
