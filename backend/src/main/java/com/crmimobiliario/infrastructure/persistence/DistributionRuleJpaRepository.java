package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.pipeline.DistributionRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DistributionRuleJpaRepository extends JpaRepository<DistributionRule, UUID> {

    List<DistributionRule> findAllByTenantIdOrderByPriorityAsc(UUID tenantId);

    List<DistributionRule> findAllByTenantIdAndActiveTrueOrderByPriorityAsc(UUID tenantId);

    Optional<DistributionRule> findByIdAndTenantId(UUID id, UUID tenantId);
}
