package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.ingestion.LeadIngestionLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LeadIngestionLogJpaRepository extends JpaRepository<LeadIngestionLog, UUID> {

    List<LeadIngestionLog> findTop50ByTenantIdOrderByCreatedAtDesc(UUID tenantId);
}
