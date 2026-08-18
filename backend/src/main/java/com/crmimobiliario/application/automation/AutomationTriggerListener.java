package com.crmimobiliario.application.automation;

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
public class AutomationTriggerListener {

    private final ObjectMapper objectMapper;
    private final AutomationEngineProcessor processor;

    @RabbitListener(queues = RabbitMQConfig.AUTOMATION_TRIGGER_QUEUE)
    public void onMessage(String rawJson) {
        AutomationTriggerMessage message;
        try {
            message = objectMapper.readValue(rawJson, AutomationTriggerMessage.class);
        } catch (RuntimeException ex) {
            log.error("Mensagem de gatilho de automação ilegível, descartando: {}", ex.getMessage());
            return;
        }

        try {
            TenantContext.set(message.tenantId());
            processor.onTrigger(message);
        } catch (RuntimeException ex) {
            log.error("Falha ao processar gatilho de automação {} (tenant {})", message.triggerType(), message.tenantId(), ex);
        } finally {
            TenantContext.clear();
        }
    }
}
