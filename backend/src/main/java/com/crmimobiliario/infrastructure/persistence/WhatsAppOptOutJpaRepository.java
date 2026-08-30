package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.whatsapp.WhatsAppOptOut;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WhatsAppOptOutJpaRepository extends JpaRepository<WhatsAppOptOut, UUID> {

    boolean existsByTenantIdAndPhone(UUID tenantId, String phone);

    Optional<WhatsAppOptOut> findByTenantIdAndPhone(UUID tenantId, String phone);

    Optional<WhatsAppOptOut> findByIdAndTenantId(UUID id, UUID tenantId);

    List<WhatsAppOptOut> findAllByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    List<WhatsAppOptOut> findAllByTenantIdAndPhoneContainingOrderByCreatedAtDesc(UUID tenantId, String phone);
}
