package com.crmimobiliario.application.ai;

/** Resultado de uma checagem ao vivo do provedor de IA configurado (Fase 9). */
public record AiHealthResponse(boolean success, long latencyMs, String model, String response, String errorMessage) {
}
