package com.crmimobiliario.integrations.ai;

import tools.jackson.databind.JsonNode;

/**
 * Camada abstrata sobre o provedor de LLM (Fase 9). Trocar de provedor
 * (Anthropic, outro LLM, self-hosted) significa escrever uma nova
 * implementação desta interface — nenhum serviço em {@code application.ai}
 * conhece a OpenAI diretamente.
 */
public interface AiClient {

    /** Completação em texto livre — usada para geração de mensagem/resumo. */
    String complete(String systemPrompt, String userPrompt);

    /**
     * Completação com saída estruturada em JSON — usada quando o chamador
     * precisa extrair campos específicos (score, sugestões, etc.) de forma
     * confiável em vez de fazer parsing de texto livre.
     */
    JsonNode completeJson(String systemPrompt, String userPrompt);

    /** Vetor de embedding (1536 dimensões) para busca semântica — memória do agente de IA. */
    float[] embed(String text);
}
