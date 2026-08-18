package com.crmimobiliario.application.ingestion;

import com.crmimobiliario.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class LeadIngestionPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    /**
     * Publica só depois que a transação atual (a que grava o
     * LeadIngestionLog QUEUED) commitar. Sem isso, sob carga suficiente, o
     * RabbitMQ entrega a mensagem antes do commit terminar e o worker
     * assíncrono não encontra o log ainda — condição de corrida latente,
     * explicitada ao aumentar o número de consumidores concorrentes na Fase 9.
     */
    public void publish(LeadIngestionMessage message) {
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

    private void doPublish(LeadIngestionMessage message) {
        String json = objectMapper.writeValueAsString(message);
        rabbitTemplate.convertAndSend(RabbitMQConfig.LEAD_INGESTION_EXCHANGE, RabbitMQConfig.LEAD_INGESTION_ROUTING_KEY, json);
    }
}
