package com.crmimobiliario.application.ai;

import com.crmimobiliario.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class MessageAiAnalysisPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    /** Mesmo motivo do LeadAiInsightPublisher: publica só depois da mensagem de WhatsApp estar commitada no banco. */
    public void publish(MessageAiAnalysisMessage message) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    doPublish(message);
                }
            });
        } else {
            doPublish(message);
        }
    }

    private void doPublish(MessageAiAnalysisMessage message) {
        String json = objectMapper.writeValueAsString(message);
        rabbitTemplate.convertAndSend(RabbitMQConfig.MESSAGE_AI_ANALYSIS_EXCHANGE, RabbitMQConfig.MESSAGE_AI_ANALYSIS_ROUTING_KEY, json);
    }
}
