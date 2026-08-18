package com.crmimobiliario.application.automation;

import com.crmimobiliario.application.lead.LeadService;
import com.crmimobiliario.application.notification.EmailNotificationMessage;
import com.crmimobiliario.application.notification.EmailNotificationPublisher;
import com.crmimobiliario.application.task.TaskService;
import com.crmimobiliario.application.whatsapp.WhatsAppOutboundMessageSender;
import com.crmimobiliario.domain.automation.AutomationActionKind;
import com.crmimobiliario.domain.whatsapp.WhatsAppConversation;
import com.crmimobiliario.domain.whatsapp.WhatsAppInstance;
import com.crmimobiliario.infrastructure.persistence.WhatsAppConversationJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppInstanceJpaRepository;
import com.crmimobiliario.integrations.ai.AiClient;
import com.crmimobiliario.shared.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Comparator;
import java.util.Map;
import java.util.UUID;

/**
 * Executa um node ACTION do fluxo (exceto WAIT, tratado à parte pelo
 * AutomationEngineProcessor). Cada ramo delega para um serviço já existente
 * — nenhuma regra de negócio nova é criada aqui, só orquestração.
 */
@Service
@RequiredArgsConstructor
public class AutomationActionExecutor {

    private final TaskService taskService;
    private final LeadService leadService;
    private final EmailNotificationPublisher emailNotificationPublisher;
    private final AiClient aiClient;
    private final WhatsAppConversationJpaRepository whatsAppConversationJpaRepository;
    private final WhatsAppInstanceJpaRepository whatsAppInstanceJpaRepository;
    private final WhatsAppOutboundMessageSender whatsAppOutboundMessageSender;
    private final RestClient restClient = RestClient.create();

    public Map<String, Object> execute(UUID tenantId, String kind, Map<String, Object> config, Map<String, Object> context) {
        AutomationActionKind actionKind;
        try {
            actionKind = AutomationActionKind.valueOf(kind);
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new BusinessException("Tipo de ação desconhecido: " + kind);
        }

        return switch (actionKind) {
            case CREATE_TASK -> createTask(tenantId, config, context);
            case MOVE_PIPELINE_STAGE -> movePipelineStage(tenantId, config, context);
            case ASSIGN_AGENT -> assignAgent(tenantId, config, context);
            case ADD_TAG -> addTag(tenantId, config, context);
            case SEND_EMAIL -> sendEmail(tenantId, config, context);
            case SEND_WHATSAPP -> sendWhatsApp(tenantId, config, context);
            case RUN_AI -> runAi(config, context);
            case WEBHOOK -> webhook(config, context);
            case WAIT -> throw new BusinessException("WAIT não é executado diretamente pelo AutomationActionExecutor");
        };
    }

    private Map<String, Object> createTask(UUID tenantId, Map<String, Object> config, Map<String, Object> context) {
        String title = stringConfig(config, "title", "Tarefa automática");
        String description = stringConfig(config, "description", null);
        UUID leadId = uuidFromContext(context, "leadId");
        UUID assignedUserId = uuidConfig(config, "assignedUserId");
        if (assignedUserId == null) {
            assignedUserId = uuidFromContext(context, "responsibleUserId");
        }
        if (assignedUserId == null) {
            throw new BusinessException("Nenhum responsável disponível para atribuir a tarefa");
        }
        taskService.createSystemTask(tenantId, assignedUserId, leadId, title, description);
        return Map.of("title", title, "assignedUserId", assignedUserId.toString());
    }

    private Map<String, Object> movePipelineStage(UUID tenantId, Map<String, Object> config, Map<String, Object> context) {
        UUID leadId = requireUuidFromContext(context, "leadId");
        UUID stageId = requireUuidConfig(config, "stageId");
        leadService.systemMoveToStage(tenantId, leadId, stageId);
        return Map.of("stageId", stageId.toString());
    }

    private Map<String, Object> assignAgent(UUID tenantId, Map<String, Object> config, Map<String, Object> context) {
        UUID leadId = requireUuidFromContext(context, "leadId");
        UUID userId = requireUuidConfig(config, "userId");
        leadService.systemAssignAgent(tenantId, leadId, userId);
        return Map.of("userId", userId.toString());
    }

    private Map<String, Object> addTag(UUID tenantId, Map<String, Object> config, Map<String, Object> context) {
        UUID leadId = requireUuidFromContext(context, "leadId");
        UUID tagId = requireUuidConfig(config, "tagId");
        leadService.systemAddTag(tenantId, leadId, tagId);
        return Map.of("tagId", tagId.toString());
    }

    private Map<String, Object> sendEmail(UUID tenantId, Map<String, Object> config, Map<String, Object> context) {
        UUID userId = uuidConfig(config, "userId");
        if (userId == null) {
            userId = uuidFromContext(context, "responsibleUserId");
        }
        if (userId == null) {
            throw new BusinessException("Nenhum destinatário disponível para o e-mail");
        }
        String subject = interpolate(stringConfig(config, "subject", "Notificação automática"), context);
        String body = interpolate(stringConfig(config, "body", ""), context);
        emailNotificationPublisher.publish(new EmailNotificationMessage(tenantId, userId, subject, body));
        return Map.of("userId", userId.toString());
    }

    private Map<String, Object> sendWhatsApp(UUID tenantId, Map<String, Object> config, Map<String, Object> context) {
        UUID leadId = requireUuidFromContext(context, "leadId");
        String message = interpolate(stringConfig(config, "message", ""), context);

        WhatsAppConversation conversation = whatsAppConversationJpaRepository.findAllByTenantIdAndLeadId(tenantId, leadId).stream()
                .max(Comparator.comparing(WhatsAppConversation::getLastMessageAt, Comparator.nullsFirst(Comparator.naturalOrder())))
                .orElseThrow(() -> new BusinessException("Nenhuma conversa de WhatsApp encontrada para este lead"));
        WhatsAppInstance instance = whatsAppInstanceJpaRepository.findById(conversation.getInstanceId())
                .orElseThrow(() -> new BusinessException("Instância de WhatsApp da conversa não encontrada"));

        whatsAppOutboundMessageSender.send(instance, conversation, message, null, false);
        return Map.of("conversationId", conversation.getId().toString());
    }

    private Map<String, Object> runAi(Map<String, Object> config, Map<String, Object> context) {
        String systemPrompt = stringConfig(config, "systemPrompt", "Você é um assistente de automação de um CRM imobiliário.");
        String userPrompt = interpolate(stringConfig(config, "prompt", ""), context);
        String result = aiClient.complete(systemPrompt, userPrompt);
        return Map.of("result", result != null ? result : "");
    }

    private Map<String, Object> webhook(Map<String, Object> config, Map<String, Object> context) {
        String url = stringConfig(config, "url", null);
        if (url == null || url.isBlank()) {
            throw new BusinessException("URL do webhook não configurada");
        }
        try {
            String responseBody = restClient.post().uri(url).body(context).retrieve().body(String.class);
            return Map.of("response", responseBody != null ? responseBody : "");
        } catch (RestClientException ex) {
            throw new BusinessException("Falha ao chamar webhook: " + ex.getMessage());
        }
    }

    private String interpolate(String template, Map<String, Object> context) {
        if (template == null) {
            return "";
        }
        String result = template;
        for (Map.Entry<String, Object> entry : context.entrySet()) {
            result = result.replace("{{" + entry.getKey() + "}}", entry.getValue() != null ? entry.getValue().toString() : "");
        }
        return result;
    }

    private String stringConfig(Map<String, Object> config, String key, String defaultValue) {
        Object value = config != null ? config.get(key) : null;
        return value != null ? value.toString() : defaultValue;
    }

    private UUID uuidConfig(Map<String, Object> config, String key) {
        return uuidOrNull(stringConfig(config, key, null));
    }

    private UUID requireUuidConfig(Map<String, Object> config, String key) {
        UUID value = uuidConfig(config, key);
        if (value == null) {
            throw new BusinessException("Configuração obrigatória ausente na ação: " + key);
        }
        return value;
    }

    private UUID uuidFromContext(Map<String, Object> context, String key) {
        Object value = context.get(key);
        return uuidOrNull(value != null ? value.toString() : null);
    }

    private UUID requireUuidFromContext(Map<String, Object> context, String key) {
        UUID value = uuidFromContext(context, key);
        if (value == null) {
            throw new BusinessException("Contexto da execução sem o campo esperado: " + key);
        }
        return value;
    }

    private UUID uuidOrNull(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
