package com.crmimobiliario.application.automation;

import com.crmimobiliario.domain.appointment.Appointment;
import com.crmimobiliario.domain.automation.AutomationExecution;
import com.crmimobiliario.domain.automation.AutomationExecutionStatus;
import com.crmimobiliario.domain.automation.AutomationExecutionStep;
import com.crmimobiliario.domain.automation.AutomationFlow;
import com.crmimobiliario.domain.automation.AutomationNodeType;
import com.crmimobiliario.domain.automation.AutomationStepStatus;
import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.whatsapp.WhatsAppConversation;
import com.crmimobiliario.domain.whatsapp.WhatsAppMessage;
import com.crmimobiliario.infrastructure.persistence.AppointmentJpaRepository;
import com.crmimobiliario.infrastructure.persistence.AutomationExecutionJpaRepository;
import com.crmimobiliario.infrastructure.persistence.AutomationExecutionStepJpaRepository;
import com.crmimobiliario.infrastructure.persistence.AutomationFlowJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppConversationJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppMessageJpaRepository;
import com.crmimobiliario.realtime.RealtimeEventPublisher;
import com.crmimobiliario.shared.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Motor de execução da Fase 10: dado um gatilho, encontra os fluxos ativos do
 * tenant e percorre o grafo de cada um (TRIGGER -> CONDITION* -> ACTION*)
 * registrando um {@link AutomationExecutionStep} por node visitado. Um node
 * ACTION de kind {@code WAIT} suspende a execução ({@code WAITING} +
 * {@code resumeAt}) em vez de rodar inline — o AutomationResumeJob chama
 * {@link #resume} quando o prazo vence.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AutomationEngineProcessor {

    private final AutomationFlowJpaRepository automationFlowJpaRepository;
    private final AutomationExecutionJpaRepository automationExecutionJpaRepository;
    private final AutomationExecutionStepJpaRepository automationExecutionStepJpaRepository;
    private final LeadJpaRepository leadJpaRepository;
    private final WhatsAppMessageJpaRepository whatsAppMessageJpaRepository;
    private final WhatsAppConversationJpaRepository whatsAppConversationJpaRepository;
    private final AppointmentJpaRepository appointmentJpaRepository;
    private final AutomationConditionEvaluator conditionEvaluator;
    private final AutomationActionExecutor actionExecutor;
    private final RealtimeEventPublisher realtimeEventPublisher;
    private final ObjectMapper objectMapper;

    @Transactional
    public void onTrigger(AutomationTriggerMessage message) {
        List<AutomationFlow> flows = automationFlowJpaRepository
                .findAllByTenantIdAndTriggerTypeAndActiveTrue(message.tenantId(), message.triggerType());
        if (flows.isEmpty()) {
            return;
        }

        Map<String, Object> context = buildContext(message.triggerType(), message.entityId());
        if (context == null) {
            log.warn("Gatilho {} para entidade {} ignorado: entidade não encontrada", message.triggerType(), message.entityId());
            return;
        }

        for (AutomationFlow flow : flows) {
            AutomationFlowDefinition definition;
            try {
                definition = parseDefinition(flow.getDefinition());
            } catch (RuntimeException ex) {
                log.error("Fluxo de automação {} com definição inválida, pulando", flow.getId(), ex);
                continue;
            }
            AutomationNode triggerNode = findNodeByType(definition, AutomationNodeType.TRIGGER);
            if (triggerNode == null) {
                continue;
            }

            AutomationExecution execution = new AutomationExecution();
            execution.setTenantId(message.tenantId());
            execution.setFlowId(flow.getId());
            execution.setTriggerType(message.triggerType());
            execution.setEntityId(message.entityId());
            execution.setStatus(AutomationExecutionStatus.RUNNING);
            execution.setStartedAt(Instant.now());
            execution = automationExecutionJpaRepository.save(execution);
            broadcastExecutionEvent(execution);

            walk(execution, definition, triggerNode.id(), new LinkedHashMap<>(context));
        }
    }

    @Transactional
    public void resume(AutomationExecution execution) {
        AutomationFlow flow = automationFlowJpaRepository.findById(execution.getFlowId()).orElse(null);
        if (flow == null) {
            failExecution(execution, "Fluxo de automação não encontrado mais");
            return;
        }
        AutomationFlowDefinition definition;
        try {
            definition = parseDefinition(flow.getDefinition());
        } catch (RuntimeException ex) {
            failExecution(execution, "Definição do fluxo inválida: " + ex.getMessage());
            return;
        }

        Map<String, Object> context = execution.getContext() != null
                ? objectMapper.readValue(execution.getContext(), Map.class)
                : new LinkedHashMap<>();
        execution.setStatus(AutomationExecutionStatus.RUNNING);
        execution.setResumeAt(null);
        automationExecutionJpaRepository.save(execution);
        broadcastExecutionEvent(execution);

        walk(execution, definition, execution.getCurrentNodeId(), context);
    }

    private void walk(AutomationExecution execution, AutomationFlowDefinition definition, String fromNodeId, Map<String, Object> context) {
        String currentId = fromNodeId;
        while (true) {
            AutomationNode currentNode = findNode(definition, currentId);
            String handle = null;

            if (currentNode != null && currentNode.type() == AutomationNodeType.CONDITION) {
                boolean matched;
                try {
                    matched = conditionEvaluator.evaluate(currentNode.config(), context);
                } catch (RuntimeException ex) {
                    logStep(execution, currentNode, AutomationStepStatus.FAILED, null, ex.getMessage());
                    failExecution(execution, ex.getMessage());
                    return;
                }
                logStep(execution, currentNode, AutomationStepStatus.COMPLETED, Map.of("matched", matched), null);
                handle = matched ? "true" : "false";
            }

            List<AutomationEdge> outgoing = edgesFrom(definition, currentId, handle);
            if (outgoing.isEmpty()) {
                completeExecution(execution);
                return;
            }
            AutomationEdge edge = outgoing.get(0);
            AutomationNode nextNode = findNode(definition, edge.target());
            if (nextNode == null) {
                completeExecution(execution);
                return;
            }

            if (nextNode.type() == AutomationNodeType.ACTION && "WAIT".equals(nextNode.kind())) {
                suspendForWait(execution, nextNode, context);
                return;
            }
            if (nextNode.type() == AutomationNodeType.ACTION) {
                if (!executeActionStep(execution, nextNode, context)) {
                    failExecution(execution, "Ação \"" + nextNode.id() + "\" falhou");
                    return;
                }
            }
            currentId = nextNode.id();
        }
    }

    private boolean executeActionStep(AutomationExecution execution, AutomationNode node, Map<String, Object> context) {
        try {
            Map<String, Object> output = actionExecutor.execute(execution.getTenantId(), node.kind(), node.config(), context);
            logStep(execution, node, AutomationStepStatus.COMPLETED, output, null);
            return true;
        } catch (RuntimeException ex) {
            logStep(execution, node, AutomationStepStatus.FAILED, null, ex.getMessage());
            return false;
        }
    }

    private void suspendForWait(AutomationExecution execution, AutomationNode waitNode, Map<String, Object> context) {
        Duration duration = Duration.ofSeconds(longConfig(waitNode.config(), "seconds"))
                .plusMinutes(longConfig(waitNode.config(), "minutes"))
                .plusHours(longConfig(waitNode.config(), "hours"));
        Instant resumeAt = Instant.now().plus(duration);

        execution.setStatus(AutomationExecutionStatus.WAITING);
        execution.setCurrentNodeId(waitNode.id());
        execution.setResumeAt(resumeAt);
        execution.setContext(objectMapper.writeValueAsString(context));
        automationExecutionJpaRepository.save(execution);
        broadcastExecutionEvent(execution);

        logStep(execution, waitNode, AutomationStepStatus.COMPLETED, Map.of("resumeAt", resumeAt.toString()), null);
    }

    private void completeExecution(AutomationExecution execution) {
        execution.setStatus(AutomationExecutionStatus.COMPLETED);
        execution.setFinishedAt(Instant.now());
        automationExecutionJpaRepository.save(execution);
        broadcastExecutionEvent(execution);
    }

    private void failExecution(AutomationExecution execution, String error) {
        execution.setStatus(AutomationExecutionStatus.FAILED);
        execution.setError(error);
        execution.setFinishedAt(Instant.now());
        automationExecutionJpaRepository.save(execution);
        broadcastExecutionEvent(execution);
    }

    /** Broadcast bruto (sem payload rico) — o cliente só invalida a query de execuções, mesmo padrão de LeadService#broadcastPipelineEvent. */
    private void broadcastExecutionEvent(AutomationExecution execution) {
        realtimeEventPublisher.broadcastTenant(execution.getTenantId(), "automation",
                Map.of("flowId", execution.getFlowId().toString(), "executionId", execution.getId().toString()));
    }

    private void logStep(AutomationExecution execution, AutomationNode node, AutomationStepStatus status,
                          Map<String, Object> output, String error) {
        AutomationExecutionStep step = new AutomationExecutionStep();
        step.setTenantId(execution.getTenantId());
        step.setExecutionId(execution.getId());
        step.setNodeId(node.id());
        step.setNodeType(node.type().name());
        step.setInput(objectMapper.writeValueAsString(node.config() != null ? node.config() : Map.of()));
        step.setOutput(output != null ? objectMapper.writeValueAsString(output) : null);
        step.setStatus(status);
        step.setError(error);
        step.setStartedAt(Instant.now());
        step.setFinishedAt(Instant.now());
        automationExecutionStepJpaRepository.save(step);
    }

    private Map<String, Object> buildContext(com.crmimobiliario.domain.automation.AutomationTriggerType triggerType, UUID entityId) {
        return switch (triggerType) {
            case LEAD_CREATED, LEAD_UPDATED, LEAD_LOST, LEAD_WON, PIPELINE_STAGE_CHANGED -> leadContext(entityId);
            case WHATSAPP_MESSAGE_RECEIVED -> messageContext(entityId);
            case APPOINTMENT_SCHEDULED -> appointmentContext(entityId);
        };
    }

    private Map<String, Object> leadContext(UUID leadId) {
        Lead lead = leadJpaRepository.findById(leadId).orElse(null);
        if (lead == null) {
            return null;
        }
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("leadId", lead.getId().toString());
        context.put("leadName", lead.getName());
        context.put("source", lead.getSource() != null ? lead.getSource().name() : null);
        context.put("status", lead.getStatus() != null ? lead.getStatus().name() : null);
        context.put("city", lead.getCity());
        context.put("state", lead.getState());
        context.put("score", lead.getScore());
        context.put("responsibleUserId", lead.getResponsibleUserId() != null ? lead.getResponsibleUserId().toString() : null);
        context.put("propertyTypeInterest", lead.getPropertyTypeInterest() != null ? lead.getPropertyTypeInterest().name() : null);
        return context;
    }

    private Map<String, Object> messageContext(UUID messageId) {
        WhatsAppMessage message = whatsAppMessageJpaRepository.findById(messageId).orElse(null);
        if (message == null) {
            return null;
        }
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("messageId", message.getId().toString());
        context.put("messageContent", message.getContent());

        WhatsAppConversation conversation = whatsAppConversationJpaRepository.findById(message.getConversationId()).orElse(null);
        if (conversation != null && conversation.getLeadId() != null) {
            Map<String, Object> leadContext = leadContext(conversation.getLeadId());
            if (leadContext != null) {
                context.putAll(leadContext);
            }
        }
        return context;
    }

    private Map<String, Object> appointmentContext(UUID appointmentId) {
        Appointment appointment = appointmentJpaRepository.findById(appointmentId).orElse(null);
        if (appointment == null) {
            return null;
        }
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("appointmentId", appointment.getId().toString());
        context.put("appointmentTitle", appointment.getTitle());

        if (appointment.getLeadId() != null) {
            Map<String, Object> leadContext = leadContext(appointment.getLeadId());
            if (leadContext != null) {
                context.putAll(leadContext);
            }
        }
        return context;
    }

    private AutomationFlowDefinition parseDefinition(String definitionJson) {
        AutomationFlowDefinition definition = objectMapper.readValue(definitionJson, AutomationFlowDefinition.class);
        if (definition.nodes() == null || definition.edges() == null) {
            throw new BusinessException("Definição do fluxo sem nodes/edges");
        }
        return definition;
    }

    private AutomationNode findNodeByType(AutomationFlowDefinition definition, AutomationNodeType type) {
        return definition.nodes().stream().filter(n -> n.type() == type).findFirst().orElse(null);
    }

    private AutomationNode findNode(AutomationFlowDefinition definition, String nodeId) {
        return definition.nodes().stream().filter(n -> n.id().equals(nodeId)).findFirst().orElse(null);
    }

    private List<AutomationEdge> edgesFrom(AutomationFlowDefinition definition, String nodeId, String handle) {
        return definition.edges().stream()
                .filter(e -> e.source().equals(nodeId))
                .filter(e -> handle == null || handle.equals(e.sourceHandle()))
                .toList();
    }

    private long longConfig(Map<String, Object> config, String key) {
        Object value = config != null ? config.get(key) : null;
        if (value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }
}
