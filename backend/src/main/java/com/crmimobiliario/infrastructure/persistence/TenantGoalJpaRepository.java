package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.dashboard.TenantGoal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TenantGoalJpaRepository extends JpaRepository<TenantGoal, UUID> {

    Optional<TenantGoal> findByTenantIdAndYearMonth(UUID tenantId, String yearMonth);
}
