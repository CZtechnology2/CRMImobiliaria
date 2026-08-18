package com.crmimobiliario.application.automation;

import com.crmimobiliario.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class AutomationTriggerPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    /** Publica só depois que a transação atual commitar — mesmo motivo de LeadAiInsightPublisher. */
    public void publish(AutomationTriggerMessage message) {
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

    private void doPublish(AutomationTriggerMessage message) {
        String json = objectMapper.writeValueAsString(message);
        rabbitTemplate.convertAndSend(RabbitMQConfig.AUTOMATION_TRIGGER_EXCHANGE, RabbitMQConfig.AUTOMATION_TRIGGER_ROUTING_KEY, json);
    }
}
