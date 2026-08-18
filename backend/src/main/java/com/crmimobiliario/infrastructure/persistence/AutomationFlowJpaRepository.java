package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.automation.AutomationFlow;
import com.crmimobiliario.domain.automation.AutomationTriggerType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AutomationFlowJpaRepository extends JpaRepository<AutomationFlow, UUID> {

    List<AutomationFlow> findAllByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    Optional<AutomationFlow> findByIdAndTenantId(UUID id, UUID tenantId);

    List<AutomationFlow> findAllByTenantIdAndTriggerTypeAndActiveTrue(UUID tenantId, AutomationTriggerType triggerType);
}
