package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.ingestion.IngestionChannel;
import com.crmimobiliario.domain.ingestion.IngestionIdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface IngestionIdempotencyJpaRepository extends JpaRepository<IngestionIdempotencyRecord, UUID> {

    Optional<IngestionIdempotencyRecord> findByTenantIdAndChannelAndExternalId(
            UUID tenantId, IngestionChannel channel, String externalId);
}
