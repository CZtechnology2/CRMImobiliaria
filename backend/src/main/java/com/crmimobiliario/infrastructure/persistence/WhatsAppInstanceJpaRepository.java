package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.whatsapp.WhatsAppInstance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WhatsAppInstanceJpaRepository extends JpaRepository<WhatsAppInstance, UUID> {

    List<WhatsAppInstance> findAllByTenantId(UUID tenantId);

    Optional<WhatsAppInstance> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<WhatsAppInstance> findByWebhookToken(String webhookToken);

    boolean existsByProviderInstanceName(String providerInstanceName);
}
