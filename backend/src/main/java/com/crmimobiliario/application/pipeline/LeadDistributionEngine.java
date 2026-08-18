package com.crmimobiliario.application.pipeline;

import com.crmimobiliario.domain.client.Client;
import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.lead.LeadStatus;
import com.crmimobiliario.domain.pipeline.DistributionRule;
import com.crmimobiliario.domain.user.Role;
import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.domain.user.UserStatus;
import com.crmimobiliario.infrastructure.persistence.ClientJpaRepository;
import com.crmimobiliario.infrastructure.persistence.DistributionRuleJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Motor de distribuição automática de leads. Avalia as regras ativas de um
 * tenant em ordem de prioridade; a primeira regra cujos filtros (origem,
 * tipo de imóvel, cidade, disponibilidade) deixam candidatos elegíveis
 * decide o corretor, via a estratégia configurada. Isso é o que torna as
 * regras "combináveis": cada uma pode restringir o pool e/ou escolher entre
 * os que sobraram, e a próxima regra é a rede de segurança caso a atual não
 * encontre ninguém.
 */
@Service
@RequiredArgsConstructor
public class LeadDistributionEngine {

    private static final Set<LeadStatus> CLOSED_STATUSES = EnumSet.of(LeadStatus.WON, LeadStatus.LOST, LeadStatus.MERGED);

    private final DistributionRuleJpaRepository distributionRuleJpaRepository;
    private final LeadJpaRepository leadJpaRepository;
    private final UserJpaRepository userJpaRepository;
    private final ClientJpaRepository clientJpaRepository;

    public record Decision(UUID userId, UUID ruleId) {
    }

    @Transactional(readOnly = true)
    public Optional<Decision> selectAgent(Lead lead, UUID tenantId) {
        List<DistributionRule> rules = distributionRuleJpaRepository.findAllByTenantIdAndActiveTrueOrderByPriorityAsc(tenantId);

        for (DistributionRule rule : rules) {
            if (rule.getSourceFilter() != null && rule.getSourceFilter() != lead.getSource()) {
                continue;
            }
            if (rule.getPropertyTypeFilter() != null && rule.getPropertyTypeFilter() != lead.getPropertyTypeInterest()) {
                continue;
            }

            List<User> candidates = candidatePool(rule, tenantId);

            if (rule.isRequireAvailability()) {
                candidates = candidates.stream().filter(User::isAvailableForDistribution).toList();
            }
            if (rule.isRequireCityMatch()) {
                if (lead.getCity() == null || lead.getCity().isBlank()) {
                    continue;
                }
                candidates = candidates.stream()
                        .filter(u -> lead.getCity().equalsIgnoreCase(u.getCity()))
                        .toList();
            }
            if (candidates.isEmpty()) {
                continue;
            }

            UUID chosen = switch (rule.getStrategy()) {
                case ROUND_ROBIN -> pickRoundRobin(candidates, tenantId);
                case LEAST_LEADS -> pickLeastLeads(candidates, tenantId);
                case HIGHEST_CONVERSION -> pickHighestConversion(candidates, tenantId);
                case FAVORITE_AGENT -> pickFavoriteAgent(lead, candidates);
            };

            if (chosen != null) {
                return Optional.of(new Decision(chosen, rule.getId()));
            }
        }

        return Optional.empty();
    }

    private List<User> candidatePool(DistributionRule rule, UUID tenantId) {
        if (!rule.getAgents().isEmpty()) {
            return rule.getAgents().stream()
                    .filter(u -> u.getStatus() == UserStatus.ACTIVE && tenantId.equals(u.getTenantId()))
                    .toList();
        }
        return userJpaRepository.findAllByTenantIdAndRoleAndStatus(tenantId, Role.AGENT, UserStatus.ACTIVE);
    }

    private UUID pickRoundRobin(List<User> candidates, UUID tenantId) {
        return candidates.stream()
                .min(Comparator.comparing(u -> lastDistributedAt(tenantId, u.getId())))
                .map(User::getId)
                .orElse(null);
    }

    private Instant lastDistributedAt(UUID tenantId, UUID userId) {
        return leadJpaRepository.findTopByTenantIdAndResponsibleUserIdOrderByDistributedAtDesc(tenantId, userId)
                .map(Lead::getDistributedAt)
                .orElse(Instant.EPOCH);
    }

    private UUID pickLeastLeads(List<User> candidates, UUID tenantId) {
        return candidates.stream()
                .min(Comparator.comparingLong(u ->
                        leadJpaRepository.countByTenantIdAndResponsibleUserIdAndStatusNotIn(tenantId, u.getId(), CLOSED_STATUSES)))
                .map(User::getId)
                .orElse(null);
    }

    private UUID pickHighestConversion(List<User> candidates, UUID tenantId) {
        return candidates.stream()
                .max(Comparator.comparingDouble(u -> conversionRate(tenantId, u.getId())))
                .map(User::getId)
                .orElse(null);
    }

    private double conversionRate(UUID tenantId, UUID userId) {
        long won = leadJpaRepository.countByTenantIdAndResponsibleUserIdAndStatus(tenantId, userId, LeadStatus.WON);
        long lost = leadJpaRepository.countByTenantIdAndResponsibleUserIdAndStatus(tenantId, userId, LeadStatus.LOST);
        long total = won + lost;
        return total == 0 ? 0.0 : (double) won / total;
    }

    private UUID pickFavoriteAgent(Lead lead, List<User> candidates) {
        if (lead.getClientId() == null) {
            return null;
        }
        return clientJpaRepository.findById(lead.getClientId())
                .map(Client::getFavoriteAgentId)
                .filter(Objects::nonNull)
                .filter(favoriteId -> candidates.stream().anyMatch(c -> c.getId().equals(favoriteId)))
                .orElse(null);
    }
}
