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
public class LeadAiInsightListener {

    private final ObjectMapper objectMapper;
    private final LeadAiInsightProcessor processor;

    @RabbitListener(queues = RabbitMQConfig.LEAD_AI_INSIGHT_QUEUE)
    public void onMessage(String rawJson) {
        LeadAiInsightMessage message;
        try {
            message = objectMapper.readValue(rawJson, LeadAiInsightMessage.class);
        } catch (RuntimeException ex) {
            log.error("Mensagem de análise de IA de lead ilegível, descartando: {}", ex.getMessage());
            return;
        }

        try {
            TenantContext.set(message.tenantId());
            processor.analyze(message);
        } catch (RuntimeException ex) {
            log.error("Falha ao analisar lead {} com IA", message.leadId(), ex);
        } finally {
            TenantContext.clear();
        }
    }
}
