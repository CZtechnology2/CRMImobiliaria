package com.crmimobiliario.application.ai;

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
public class ConversationAgentListener {

    private final ObjectMapper objectMapper;
    private final ConversationAgentProcessor processor;

    @RabbitListener(queues = RabbitMQConfig.CONVERSATION_AGENT_TURN_QUEUE)
    public void onMessage(String rawJson) {
        ConversationAgentTurnMessage message;
        try {
            message = objectMapper.readValue(rawJson, ConversationAgentTurnMessage.class);
        } catch (RuntimeException ex) {
            log.error("Mensagem de turno do agente de IA ilegível, descartando: {}", ex.getMessage());
            return;
        }

        try {
            TenantContext.set(message.tenantId());
            processor.processTurn(message);
        } catch (RuntimeException ex) {
            log.error("Falha ao processar turno do agente de IA para a conversa {}", message.conversationId(), ex);
        } finally {
            TenantContext.clear();
        }
    }
}
