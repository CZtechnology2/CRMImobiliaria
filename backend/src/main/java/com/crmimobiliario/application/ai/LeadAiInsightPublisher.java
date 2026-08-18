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
public class LeadAiInsightPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    /**
     * Publica só depois que a transação atual (a que criou o lead) commitar.
     * Sem isso, o RabbitMQ entrega a mensagem rápido demais numa instância
     * local — o worker assíncrono tenta reler o lead antes do commit
     * terminar e não encontra nada, porque a transação ainda não é visível
     * para outras conexões.
     */
    public void publish(LeadAiInsightMessage message) {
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

    private void doPublish(LeadAiInsightMessage message) {
        String json = objectMapper.writeValueAsString(message);
        rabbitTemplate.convertAndSend(RabbitMQConfig.LEAD_AI_INSIGHT_EXCHANGE, RabbitMQConfig.LEAD_AI_INSIGHT_ROUTING_KEY, json);
    }
}
