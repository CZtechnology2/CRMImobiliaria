package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.lead.LeadStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeadJpaRepository extends JpaRepository<Lead, UUID>, JpaSpecificationExecutor<Lead> {

    Optional<Lead> findByIdAndTenantId(UUID id, UUID tenantId);

    long countByTenantIdAndResponsibleUserIdAndStatusNotIn(UUID tenantId, UUID responsibleUserId, Collection<LeadStatus> excludedStatuses);

    long countByTenantIdAndResponsibleUserIdAndStatus(UUID tenantId, UUID responsibleUserId, LeadStatus status);

    Optional<Lead> findTopByTenantIdAndResponsibleUserIdOrderByDistributedAtDesc(UUID tenantId, UUID responsibleUserId);

    @Modifying
    @Query("update Lead l set l.pipelineStageId = :targetStageId where l.tenantId = :tenantId and l.pipelineStageId = :sourceStageId")
    void reassignStage(@Param("tenantId") UUID tenantId, @Param("sourceStageId") UUID sourceStageId, @Param("targetStageId") UUID targetStageId);

    long countByTenantIdAndCreatedAtGreaterThanEqual(UUID tenantId, Instant since);

    long countByTenantIdAndStatus(UUID tenantId, LeadStatus status);

    long countByTenantIdAndScoreGreaterThanEqual(UUID tenantId, int score);

    long countByTenantIdAndStatusAndUpdatedAtGreaterThanEqual(UUID tenantId, LeadStatus status, Instant since);

    @Query(value = "SELECT source, COUNT(*) FROM leads WHERE tenant_id = :tenantId AND created_at >= :since GROUP BY source",
            nativeQuery = true)
    List<Object[]> countBySourceSince(@Param("tenantId") UUID tenantId, @Param("since") Instant since);

    @Query(value = "SELECT status, COUNT(*) FROM leads WHERE tenant_id = :tenantId AND created_at >= :since GROUP BY status",
            nativeQuery = true)
    List<Object[]> countByStatusSince(@Param("tenantId") UUID tenantId, @Param("since") Instant since);

    @Query(value = "SELECT pipeline_stage_id, COUNT(*) FROM leads "
            + "WHERE tenant_id = :tenantId AND status <> 'MERGED' GROUP BY pipeline_stage_id",
            nativeQuery = true)
    List<Object[]> countByStageForFunnel(@Param("tenantId") UUID tenantId);

    @Query(value = "SELECT responsible_user_id, status, COUNT(*) FROM leads "
            + "WHERE tenant_id = :tenantId AND responsible_user_id IS NOT NULL AND created_at >= :since "
            + "GROUP BY responsible_user_id, status",
            nativeQuery = true)
    List<Object[]> countByAgentAndStatusSince(@Param("tenantId") UUID tenantId, @Param("since") Instant since);

    @Query(value = "SELECT l.responsible_user_id, AVG(EXTRACT(EPOCH FROM (fa.created_at - l.created_at))) "
            + "FROM leads l "
            + "JOIN LATERAL ("
            + "  SELECT a.created_at FROM lead_activities a "
            + "  WHERE a.lead_id = l.id AND a.type <> 'CREATED' "
            + "  ORDER BY a.created_at ASC LIMIT 1"
            + ") fa ON true "
            + "WHERE l.tenant_id = :tenantId AND l.created_at >= :since AND l.responsible_user_id IS NOT NULL "
            + "GROUP BY l.responsible_user_id",
            nativeQuery = true)
    List<Object[]> averageResponseSecondsByAgentSince(@Param("tenantId") UUID tenantId, @Param("since") Instant since);

    @Query(value = "SELECT EXTRACT(DOW FROM created_at)::int AS dow, EXTRACT(HOUR FROM created_at)::int AS hour, COUNT(*) "
            + "FROM leads WHERE tenant_id = :tenantId AND created_at >= :since GROUP BY dow, hour",
            nativeQuery = true)
    List<Object[]> heatmapSince(@Param("tenantId") UUID tenantId, @Param("since") Instant since);

    @Query(value = "SELECT AVG(EXTRACT(EPOCH FROM (fa.created_at - l.created_at))) "
            + "FROM leads l "
            + "JOIN LATERAL ("
            + "  SELECT a.created_at FROM lead_activities a "
            + "  WHERE a.lead_id = l.id AND a.type <> 'CREATED' "
            + "  ORDER BY a.created_at ASC LIMIT 1"
            + ") fa ON true "
            + "WHERE l.tenant_id = :tenantId AND l.created_at >= :since",
            nativeQuery = true)
    Double averageResponseSecondsSince(@Param("tenantId") UUID tenantId, @Param("since") Instant since);

    Optional<Lead> findFirstByTenantIdAndEmailAndStatusNotOrderByCreatedAtDesc(UUID tenantId, String email, LeadStatus excludedStatus);

    Optional<Lead> findFirstByTenantIdAndPhoneAndStatusNotOrderByCreatedAtDesc(UUID tenantId, String phone, LeadStatus excludedStatus);

    List<Lead> findAllByTenantIdAndNextContactAtLessThanEqualAndStatusNotIn(
            UUID tenantId, Instant threshold, Collection<LeadStatus> excludedStatuses);
}
