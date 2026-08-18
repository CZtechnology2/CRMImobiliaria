package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.pipeline.PipelineStage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PipelineStageJpaRepository extends JpaRepository<PipelineStage, UUID> {

    List<PipelineStage> findAllByTenantIdOrderByPositionAsc(UUID tenantId);

    Optional<PipelineStage> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<PipelineStage> findByTenantIdAndIsDefaultTrue(UUID tenantId);

    long countByTenantId(UUID tenantId);
}
