package com.crmimobiliario.application.automation;

import com.crmimobiliario.domain.automation.AutomationExecution;
import com.crmimobiliario.domain.automation.AutomationExecutionStep;
import com.crmimobiliario.domain.automation.AutomationFlow;
import com.crmimobiliario.domain.automation.AutomationNodeType;
import com.crmimobiliario.infrastructure.persistence.AutomationExecutionJpaRepository;
import com.crmimobiliario.infrastructure.persistence.AutomationExecutionStepJpaRepository;
import com.crmimobiliario.infrastructure.persistence.AutomationFlowJpaRepository;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AutomationFlowService {

    private final AutomationFlowJpaRepository automationFlowJpaRepository;
    private final AutomationExecutionJpaRepository automationExecutionJpaRepository;
    private final AutomationExecutionStepJpaRepository automationExecutionStepJpaRepository;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<AutomationFlowResponse> list(AuthenticatedUser actor) {
        return automationFlowJpaRepository.findAllByTenantIdOrderByCreatedAtDesc(actor.tenantId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public AutomationFlowResponse get(UUID id, AuthenticatedUser actor) {
        return toResponse(findOwned(id, actor));
    }

    @Transactional
    public AutomationFlowResponse create(AutomationFlowRequest request, AuthenticatedUser actor) {
        validateDefinition(request.definition());
        AutomationFlow flow = new AutomationFlow();
        flow.setTenantId(actor.tenantId());
        applyRequest(flow, request);
        return toResponse(automationFlowJpaRepository.save(flow));
    }

    @Transactional
    public AutomationFlowResponse update(UUID id, AutomationFlowRequest request, AuthenticatedUser actor) {
        AutomationFlow flow = findOwned(id, actor);
        validateDefinition(request.definition());
        applyRequest(flow, request);
        flow.setUpdatedAt(Instant.now());
        return toResponse(automationFlowJpaRepository.save(flow));
    }

    @Transactional
    public void delete(UUID id, AuthenticatedUser actor) {
        automationFlowJpaRepository.delete(findOwned(id, actor));
    }

    @Transactional
    public AutomationFlowResponse activate(UUID id, AuthenticatedUser actor) {
        AutomationFlow flow = findOwned(id, actor);
        validateDefinition(flow.getDefinition());
        flow.setActive(true);
        flow.setUpdatedAt(Instant.now());
        return toResponse(automationFlowJpaRepository.save(flow));
    }

    @Transactional
    public AutomationFlowResponse deactivate(UUID id, AuthenticatedUser actor) {
        AutomationFlow flow = findOwned(id, actor);
        flow.setActive(false);
        flow.setUpdatedAt(Instant.now());
        return toResponse(automationFlowJpaRepository.save(flow));
    }

    @Transactional(readOnly = true)
    public List<AutomationExecutionResponse> listExecutions(UUID flowId, AuthenticatedUser actor) {
        findOwned(flowId, actor);
        return automationExecutionJpaRepository.findAllByFlowIdAndTenantIdOrderByStartedAtDesc(flowId, actor.tenantId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public AutomationExecutionResponse getExecution(UUID executionId, AuthenticatedUser actor) {
        AutomationExecution execution = automationExecutionJpaRepository.findByIdAndTenantId(executionId, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Execução de automação não encontrada"));
        return toResponse(execution);
    }

    private AutomationFlow findOwned(UUID id, AuthenticatedUser actor) {
        return automationFlowJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Fluxo de automação não encontrado"));
    }

    private void applyRequest(AutomationFlow flow, AutomationFlowRequest request) {
        flow.setName(request.name());
        flow.setDescription(request.description());
        flow.setTriggerType(request.triggerType());
        flow.setDefinition(request.definition());
    }

    /** Garante que a definição é um JSON válido e tem pelo menos um node TRIGGER — sem isso o motor não sabe por onde começar. */
    private void validateDefinition(String definitionJson) {
        AutomationFlowDefinition definition;
        try {
            definition = objectMapper.readValue(definitionJson, AutomationFlowDefinition.class);
        } catch (RuntimeException ex) {
            throw new BusinessException("Definição do fluxo não é um JSON válido: " + ex.getMessage());
        }
        boolean hasTrigger = definition.nodes() != null
                && definition.nodes().stream().anyMatch(n -> n.type() == AutomationNodeType.TRIGGER);
        if (!hasTrigger) {
            throw new BusinessException("A definição do fluxo precisa de um node do tipo TRIGGER");
        }
    }

    private AutomationFlowResponse toResponse(AutomationFlow flow) {
        return new AutomationFlowResponse(flow.getId(), flow.getName(), flow.getDescription(), flow.getTriggerType(),
                flow.isActive(), flow.getDefinition(), flow.getCreatedAt(), flow.getUpdatedAt());
    }

    private AutomationExecutionResponse toResponse(AutomationExecution execution) {
        List<AutomationExecutionStepResponse> steps = automationExecutionStepJpaRepository
                .findAllByExecutionIdOrderByStartedAtAsc(execution.getId()).stream()
                .map(this::toResponse)
                .toList();
        return new AutomationExecutionResponse(execution.getId(), execution.getFlowId(), execution.getTriggerType(),
                execution.getEntityId(), execution.getStatus(), execution.getCurrentNodeId(), execution.getStartedAt(),
                execution.getResumeAt(), execution.getFinishedAt(), execution.getError(), steps);
    }

    private AutomationExecutionStepResponse toResponse(AutomationExecutionStep step) {
        return new AutomationExecutionStepResponse(step.getId(), step.getNodeId(), step.getNodeType(), step.getStatus(),
                step.getInput(), step.getOutput(), step.getError(), step.getStartedAt(), step.getFinishedAt());
    }
}
