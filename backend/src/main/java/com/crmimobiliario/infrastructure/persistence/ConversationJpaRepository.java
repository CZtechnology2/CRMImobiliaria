package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.conversation.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConversationJpaRepository extends JpaRepository<Conversation, UUID> {

    List<Conversation> findAllByTenantIdOrderByLastMessageAtDesc(UUID tenantId);

    Optional<Conversation> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<Conversation> findByInstanceIdAndContactIdentifier(UUID instanceId, String contactIdentifier);

    List<Conversation> findAllByTenantIdAndLeadId(UUID tenantId, UUID leadId);
}
