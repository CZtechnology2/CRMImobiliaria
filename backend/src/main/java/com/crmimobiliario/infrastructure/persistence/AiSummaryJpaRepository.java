package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.ai.AiSummary;
import com.crmimobiliario.domain.ai.AiSummaryPeriod;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface AiSummaryJpaRepository extends JpaRepository<AiSummary, UUID> {

    Optional<AiSummary> findByTenantIdAndPeriodAndReferenceDate(UUID tenantId, AiSummaryPeriod period, LocalDate referenceDate);
}
