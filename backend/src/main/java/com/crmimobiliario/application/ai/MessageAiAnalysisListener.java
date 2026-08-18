package com.crmimobiliario.application.ai;

import com.crmimobiliario.config.RabbitMQConfig;
import com.crmimobiliario.infrastructure.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
@Slf4j
public class MessageAiAnalysisListener {

    private final ObjectMapper objectMapper;
    private final MessageAiAnalysisProcessor processor;

    @RabbitListener(queues = RabbitMQConfig.MESSAGE_AI_ANALYSIS_QUEUE)
    public void onMessage(String rawJson) {
        MessageAiAnalysisMessage message;
        try {
            message = objectMapper.readValue(rawJson, MessageAiAnalysisMessage.class);
        } catch (RuntimeException ex) {
            log.error("Mensagem de análise de IA ilegível, descartando: {}", ex.getMessage());
            return;
        }

        try {
            TenantContext.set(message.tenantId());
            processor.analyze(message);
        } catch (RuntimeException ex) {
            log.error("Falha ao analisar mensagem {} com IA", message.messageId(), ex);
        } finally {
            TenantContext.clear();
        }
    }
}
