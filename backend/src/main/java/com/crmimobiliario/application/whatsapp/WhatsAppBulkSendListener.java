package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.config.RabbitMQConfig;
import com.crmimobiliario.domain.whatsapp.WhatsAppBulkRecipient;
import com.crmimobiliario.infrastructure.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.security.SecureRandom;
import java.util.List;

/**
 * Consumidor da fila de disparo em massa. O atraso entre cada envio (com
 * jitter) é o único limite anti-ban desta fase — o WPPConnect não impõe
 * nenhum no lado do servidor (ver comentário em WhatsAppBulkCampaignService).
 * Roda fora de uma requisição HTTP, então gerencia {@link TenantContext}
 * manualmente, igual ao LeadIngestionListener da Fase 5.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WhatsAppBulkSendListener {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final ObjectMapper objectMapper;
    private final WhatsAppBulkSendProcessor processor;

    @Value("${app.whatsapp.bulk-send-delay-ms:3000}")
    private long delayMillis;

    @RabbitListener(queues = RabbitMQConfig.WHATSAPP_BULK_SEND_QUEUE)
    public void onMessage(String rawJson) {
        BulkSendMessage message;
        try {
            message = objectMapper.readValue(rawJson, BulkSendMessage.class);
        } catch (RuntimeException ex) {
            log.error("Mensagem de disparo em massa ilegível, descartando: {}", ex.getMessage());
            return;
        }

        try {
            TenantContext.set(message.tenantId());
            processor.markRunning(message.campaignId());

            List<WhatsAppBulkRecipient> pending = processor.loadPendingRecipients(message.campaignId());
            boolean first = true;
            for (WhatsAppBulkRecipient recipient : pending) {
                if (!first) {
                    sleepWithJitter();
                }
                first = false;
                try {
                    processor.sendToRecipient(message.campaignId(), recipient.getId());
                } catch (RuntimeException ex) {
                    log.error("Falha ao enviar para destinatário {} da campanha {}", recipient.getId(), message.campaignId(), ex);
                }
            }

            processor.markCompleted(message.campaignId());
        } finally {
            TenantContext.clear();
        }
    }

    private void sleepWithJitter() {
        long jitter = (long) (delayMillis * 0.3 * RANDOM.nextDouble());
        try {
            Thread.sleep(delayMillis + jitter);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
