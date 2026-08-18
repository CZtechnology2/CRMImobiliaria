package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.whatsapp.WhatsAppTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WhatsAppTemplateJpaRepository extends JpaRepository<WhatsAppTemplate, UUID> {

    List<WhatsAppTemplate> findAllByTenantIdOrderByTitleAsc(UUID tenantId);

    Optional<WhatsAppTemplate> findByIdAndTenantId(UUID id, UUID tenantId);
}
