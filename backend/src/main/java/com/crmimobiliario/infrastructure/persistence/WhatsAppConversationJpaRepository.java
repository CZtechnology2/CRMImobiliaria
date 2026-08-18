package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.whatsapp.WhatsAppConversation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WhatsAppConversationJpaRepository extends JpaRepository<WhatsAppConversation, UUID> {

    List<WhatsAppConversation> findAllByTenantIdOrderByLastMessageAtDesc(UUID tenantId);

    Optional<WhatsAppConversation> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<WhatsAppConversation> findByInstanceIdAndContactPhone(UUID instanceId, String contactPhone);

    List<WhatsAppConversation> findAllByTenantIdAndLeadId(UUID tenantId, UUID leadId);
}
