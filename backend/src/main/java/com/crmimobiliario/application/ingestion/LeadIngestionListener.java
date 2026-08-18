package com.crmimobiliario.application.ingestion;

import com.crmimobiliario.config.RabbitMQConfig;
import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.infrastructure.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;

/**
 * Consumidor da fila de ingestão. Roda em uma thread do pool de listeners do
 * RabbitMQ, que nunca passa pelo {@code JwtAuthenticationFilter} — por isso
 * este é o único lugar do sistema (fora daquele filtro) que precisa
 * gerenciar {@link TenantContext} manualmente, com clear() garantido no
 * finally para não vazar o tenant de uma mensagem para a próxima reaproveitada
 * pela mesma thread pooled.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class LeadIngestionListener {

    private final ObjectMapper objectMapper;
    private final LeadIngestionProcessor processor;

    @RabbitListener(queues = RabbitMQConfig.LEAD_INGESTION_QUEUE)
    public void onMessage(String rawJson) {
        LeadIngestionMessage message;
        try {
            message = objectMapper.readValue(rawJson, LeadIngestionMessage.class);
        } catch (RuntimeException ex) {
            log.error("Mensagem de ingestão de lead ilegível, descartando: {}", ex.getMessage());
            return;
        }

        try {
            TenantContext.set(message.tenantId());
            Optional<Lead> duplicate = processor.findDuplicate(message.tenantId(), message.email(), message.phone());
            if (duplicate.isPresent()) {
                processor.markDuplicate(message, duplicate.get());
            } else {
                processor.createLeadFromMessage(message);
            }
        } catch (RuntimeException ex) {
            log.error("Falha ao processar ingestão de lead {}: {}", message.ingestionLogId(), ex.getMessage(), ex);
            try {
                processor.markFailed(message.ingestionLogId(), ex.getMessage());
            } catch (RuntimeException markFailedEx) {
                log.error("Falha ao marcar log de ingestão {} como FAILED", message.ingestionLogId(), markFailedEx);
            }
        } finally {
            TenantContext.clear();
        }
    }
}
