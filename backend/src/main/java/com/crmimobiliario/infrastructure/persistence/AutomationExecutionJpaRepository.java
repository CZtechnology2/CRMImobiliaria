package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.automation.AutomationExecution;
import com.crmimobiliario.domain.automation.AutomationExecutionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AutomationExecutionJpaRepository extends JpaRepository<AutomationExecution, UUID> {

    List<AutomationExecution> findAllByFlowIdAndTenantIdOrderByStartedAtDesc(UUID flowId, UUID tenantId);

    Optional<AutomationExecution> findByIdAndTenantId(UUID id, UUID tenantId);

    List<AutomationExecution> findAllByTenantIdAndStatusAndResumeAtLessThanEqual(
            UUID tenantId, AutomationExecutionStatus status, Instant resumeAt);
}
