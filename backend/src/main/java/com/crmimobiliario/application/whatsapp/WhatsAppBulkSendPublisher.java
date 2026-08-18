package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class WhatsAppBulkSendPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    /**
     * Publica só depois que a transação que criou a campanha/destinatários
     * commitar — mesmo motivo do LeadAiInsightPublisher (Fase 9): sem isso,
     * sob carga, o worker assíncrono pode tentar reler a campanha antes do
     * commit terminar e não encontrar nada.
     */
    public void publish(BulkSendMessage message) {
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

    private void doPublish(BulkSendMessage message) {
        String json = objectMapper.writeValueAsString(message);
        rabbitTemplate.convertAndSend(RabbitMQConfig.WHATSAPP_BULK_SEND_EXCHANGE, RabbitMQConfig.WHATSAPP_BULK_SEND_ROUTING_KEY, json);
    }
}
