package com.crmimobiliario.application.pipeline;

import com.crmimobiliario.application.audit.AuditService;
import com.crmimobiliario.application.lead.EntityRef;
import com.crmimobiliario.domain.audit.AuditAction;
import com.crmimobiliario.domain.pipeline.DistributionRule;
import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.infrastructure.persistence.DistributionRuleJpaRepository;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DistributionRuleService {

    private final DistributionRuleJpaRepository distributionRuleJpaRepository;
    private final UserJpaRepository userJpaRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<DistributionRuleResponse> list(AuthenticatedUser actor) {
        return distributionRuleJpaRepository.findAllByTenantIdOrderByPriorityAsc(actor.tenantId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public DistributionRuleResponse create(DistributionRuleRequest request, AuthenticatedUser actor) {
        DistributionRule rule = new DistributionRule();
        rule.setTenantId(actor.tenantId());
        applyRequest(rule, request, actor);
        rule.setPriority(distributionRuleJpaRepository.findAllByTenantIdOrderByPriorityAsc(actor.tenantId()).size());
        DistributionRuleResponse response = toResponse(distributionRuleJpaRepository.save(rule));
        auditService.record(AuditAction.DISTRIBUTION_RULE_CREATED, response.id(),
                "Regra de distribuição \"" + rule.getName() + "\" criada", null, response);
        return response;
    }

    @Transactional
    public DistributionRuleResponse update(UUID id, DistributionRuleRequest request, AuthenticatedUser actor) {
        DistributionRule rule = findOwned(id, actor);
        DistributionRuleResponse auditBefore = toResponse(rule);
        applyRequest(rule, request, actor);
        rule.setUpdatedAt(Instant.now());
        DistributionRuleResponse response = toResponse(distributionRuleJpaRepository.save(rule));
        auditService.record(AuditAction.DISTRIBUTION_RULE_UPDATED, id,
                "Regra de distribuição \"" + rule.getName() + "\" atualizada", auditBefore, response);
        return response;
    }

    @Transactional
    public void delete(UUID id, AuthenticatedUser actor) {
        DistributionRule rule = findOwned(id, actor);
        DistributionRuleResponse auditBefore = toResponse(rule);
        distributionRuleJpaRepository.delete(rule);
        auditService.record(AuditAction.DISTRIBUTION_RULE_DELETED, id,
                "Regra de distribuição \"" + rule.getName() + "\" excluída", auditBefore, null);
    }

    @Transactional
    public void reorder(ReorderRequest request, AuthenticatedUser actor) {
        List<DistributionRule> rules = distributionRuleJpaRepository.findAllByTenantIdOrderByPriorityAsc(actor.tenantId());
        Map<UUID, DistributionRule> byId = rules.stream().collect(Collectors.toMap(DistributionRule::getId, r -> r));
        if (!byId.keySet().equals(new HashSet<>(request.orderedIds())) || request.orderedIds().size() != rules.size()) {
            throw new BusinessException("A lista de reordenação deve conter todas as regras de distribuição, sem repetições");
        }
        List<UUID> orderedIds = request.orderedIds();
        for (int i = 0; i < orderedIds.size(); i++) {
            DistributionRule rule = byId.get(orderedIds.get(i));
            rule.setPriority(i);
            distributionRuleJpaRepository.save(rule);
        }
    }

    private DistributionRule findOwned(UUID id, AuthenticatedUser actor) {
        return distributionRuleJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Regra de distribuição não encontrada"));
    }

    private void applyRequest(DistributionRule rule, DistributionRuleRequest request, AuthenticatedUser actor) {
        rule.setName(request.name());
        rule.setStrategy(request.strategy());
        rule.setActive(request.active() == null || request.active());
        rule.setRequireCityMatch(Boolean.TRUE.equals(request.requireCityMatch()));
        rule.setRequireAvailability(Boolean.TRUE.equals(request.requireAvailability()));
        rule.setSourceFilter(request.sourceFilter());
        rule.setPropertyTypeFilter(request.propertyTypeFilter());

        rule.getAgents().clear();
        if (request.agentIds() != null) {
            for (UUID agentId : request.agentIds()) {
                User agent = userJpaRepository.findByIdAndTenantId(agentId, actor.tenantId())
                        .orElseThrow(() -> new BusinessException("Corretor informado não pertence ao seu tenant"));
                rule.getAgents().add(agent);
            }
        }
    }

    private DistributionRuleResponse toResponse(DistributionRule rule) {
        List<EntityRef> agents = rule.getAgents().stream()
                .map(u -> new EntityRef(u.getId(), u.getName()))
                .sorted(Comparator.comparing(EntityRef::label, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        return new DistributionRuleResponse(
                rule.getId(), rule.getName(), rule.getStrategy(), rule.getPriority(), rule.isActive(),
                rule.isRequireCityMatch(), rule.isRequireAvailability(),
                rule.getSourceFilter(), rule.getPropertyTypeFilter(), agents);
    }
}
