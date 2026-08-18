package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.whatsapp.WhatsAppBulkCampaign;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WhatsAppBulkCampaignJpaRepository extends JpaRepository<WhatsAppBulkCampaign, UUID> {

    List<WhatsAppBulkCampaign> findAllByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    Optional<WhatsAppBulkCampaign> findByIdAndTenantId(UUID id, UUID tenantId);
}
