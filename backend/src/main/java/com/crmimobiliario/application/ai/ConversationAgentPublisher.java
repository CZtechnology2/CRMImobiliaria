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
public class ConversationAgentPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    /** Mesmo motivo do MessageAiAnalysisPublisher: publica só depois da mensagem inbound estar commitada no banco. */
    public void publish(ConversationAgentTurnMessage message) {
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

    private void doPublish(ConversationAgentTurnMessage message) {
        String json = objectMapper.writeValueAsString(message);
        rabbitTemplate.convertAndSend(RabbitMQConfig.CONVERSATION_AGENT_TURN_EXCHANGE, RabbitMQConfig.CONVERSATION_AGENT_TURN_ROUTING_KEY, json);
    }
}
