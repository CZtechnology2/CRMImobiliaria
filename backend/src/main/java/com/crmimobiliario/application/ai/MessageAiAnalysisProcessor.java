package com.crmimobiliario.application.ai;

import com.crmimobiliario.application.notification.NotificationService;
import com.crmimobiliario.application.task.TaskService;
import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.notification.NotificationType;
import com.crmimobiliario.domain.whatsapp.MessageSentiment;
import com.crmimobiliario.domain.whatsapp.MessageUrgency;
import com.crmimobiliario.domain.whatsapp.WhatsAppConversation;
import com.crmimobiliario.domain.whatsapp.WhatsAppMessage;
import com.crmimobiliario.domain.whatsapp.WhatsAppMessageDirection;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppConversationJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppMessageJpaRepository;
import com.crmimobiliario.integrations.ai.AiClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/**
 * Worker da fila {@code message.ai-analysis} (Fase 9): classifica sentimento
 * e urgência de uma mensagem de WhatsApp recebida. Quando a urgência é
 * {@code URGENT}, cria automaticamente uma tarefa para o responsável pelo
 * lead e notifica — os demais níveis (LOW/MEDIUM/HIGH) só ficam registrados
 * na mensagem, sem disparar ação, para não virar spam (mesmo critério já
 * usado em NotificationService.EMAIL_ELIGIBLE_TYPES).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MessageAiAnalysisProcessor {

    private static final String SYSTEM_PROMPT = """
            Você é um assistente de IA para um CRM imobiliário. Classifique o \
            sentimento e a urgência de uma mensagem de WhatsApp recebida de um \
            cliente/lead. Responda ESTRITAMENTE em JSON válido, sem nenhum \
            texto fora do JSON.""";

    private final WhatsAppMessageJpaRepository messageJpaRepository;
    private final WhatsAppConversationJpaRepository conversationJpaRepository;
    private final LeadJpaRepository leadJpaRepository;
    private final AiClient aiClient;
    private final TaskService taskService;
    private final NotificationService notificationService;

    @Transactional
    public void analyze(MessageAiAnalysisMessage analysisMessage) {
        WhatsAppMessage message = messageJpaRepository.findById(analysisMessage.messageId()).orElse(null);
        if (message == null || message.getDirection() != WhatsAppMessageDirection.INBOUND) {
            return;
        }

        String prompt = """
                Mensagem recebida: "%s"

                Responda em JSON com exatamente estes campos:
                {
                  "sentiment": "POSITIVE" | "NEUTRAL" | "NEGATIVE",
                  "urgency": "LOW" | "MEDIUM" | "HIGH" | "URGENT",
                  "reasoning": "<explicação curta em português>"
                }
                """.formatted(message.getContent());

        JsonNode result;
        try {
            result = aiClient.completeJson(SYSTEM_PROMPT, prompt);
        } catch (RuntimeException ex) {
            log.error("Falha ao analisar sentimento/urgência da mensagem {}", message.getId(), ex);
            return;
        }
        if (result == null) {
            return;
        }

        MessageSentiment sentiment = enumOrNull(MessageSentiment.class, textOrNull(result, "sentiment"));
        MessageUrgency urgency = enumOrNull(MessageUrgency.class, textOrNull(result, "urgency"));
        String reasoning = textOrNull(result, "reasoning");

        message.setSentiment(sentiment);
        message.setUrgency(urgency);
        messageJpaRepository.save(message);

        if (urgency == MessageUrgency.URGENT) {
            handleUrgentMessage(message, reasoning);
        }
    }

    private void handleUrgentMessage(WhatsAppMessage message, String reasoning) {
        WhatsAppConversation conversation = conversationJpaRepository.findById(message.getConversationId()).orElse(null);
        if (conversation == null || conversation.getLeadId() == null) {
            return;
        }
        Lead lead = leadJpaRepository.findById(conversation.getLeadId()).orElse(null);
        if (lead == null || lead.getResponsibleUserId() == null) {
            return;
        }

        String title = "Mensagem urgente de " + (conversation.getContactName() != null ? conversation.getContactName() : conversation.getContactPhone());
        String description = reasoning != null ? reasoning : "A IA classificou esta mensagem de WhatsApp como urgente.";

        taskService.createSystemTask(lead.getTenantId(), lead.getResponsibleUserId(), lead.getId(), title, description);
        notificationService.create(lead.getTenantId(), lead.getResponsibleUserId(), NotificationType.URGENT_MESSAGE_DETECTED,
                title, description, lead.getId(), null);
    }

    private String textOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && !value.isNull() ? value.asString() : null;
    }

    private <T extends Enum<T>> T enumOrNull(Class<T> type, String value) {
        if (value == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
