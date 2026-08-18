package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.tenant.Tenant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TenantJpaRepository extends JpaRepository<Tenant, UUID> {

    boolean existsBySlug(String slug);

    Optional<Tenant> findBySlug(String slug);

    Optional<Tenant> findByWebhookToken(String webhookToken);
}
