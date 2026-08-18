package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.notification.Notification;
import com.crmimobiliario.domain.notification.NotificationType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationJpaRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findTop50ByTenantIdAndUserIdOrderByCreatedAtDesc(UUID tenantId, UUID userId);

    long countByTenantIdAndUserIdAndReadFalse(UUID tenantId, UUID userId);

    Optional<Notification> findByIdAndTenantIdAndUserId(UUID id, UUID tenantId, UUID userId);

    boolean existsByTenantIdAndLeadIdAndTypeAndCreatedAtGreaterThanEqual(
            UUID tenantId, UUID leadId, NotificationType type, Instant since);

    @Modifying
    @Query("update Notification n set n.read = true where n.tenantId = :tenantId and n.userId = :userId and n.read = false")
    void markAllRead(@Param("tenantId") UUID tenantId, @Param("userId") UUID userId);
}
