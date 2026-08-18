package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.chat.ChatConversation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ChatConversationJpaRepository extends JpaRepository<ChatConversation, UUID> {

    Optional<ChatConversation> findByIdAndTenantId(UUID id, UUID tenantId);
}
