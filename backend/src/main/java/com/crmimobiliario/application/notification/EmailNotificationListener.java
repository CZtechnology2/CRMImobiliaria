package com.crmimobiliario.application.notification;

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
public class EmailNotificationListener {

    private final ObjectMapper objectMapper;
    private final EmailNotificationProcessor processor;

    @RabbitListener(queues = RabbitMQConfig.EMAIL_NOTIFICATION_QUEUE)
    public void onMessage(String rawJson) {
        EmailNotificationMessage message;
        try {
            message = objectMapper.readValue(rawJson, EmailNotificationMessage.class);
        } catch (RuntimeException ex) {
            log.error("Mensagem de e-mail ilegível, descartando: {}", ex.getMessage());
            return;
        }

        try {
            TenantContext.set(message.tenantId());
            processor.send(message);
        } finally {
            TenantContext.clear();
        }
    }
}
