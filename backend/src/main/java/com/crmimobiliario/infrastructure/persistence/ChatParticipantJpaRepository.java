package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.chat.ChatParticipant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatParticipantJpaRepository extends JpaRepository<ChatParticipant, UUID> {

    List<ChatParticipant> findAllByConversationId(UUID conversationId);

    List<ChatParticipant> findAllByUserId(UUID userId);

    Optional<ChatParticipant> findByConversationIdAndUserId(UUID conversationId, UUID userId);
}
