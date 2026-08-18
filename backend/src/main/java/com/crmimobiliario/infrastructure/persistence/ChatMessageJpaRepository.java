package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.chat.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatMessageJpaRepository extends JpaRepository<ChatMessage, UUID> {

    List<ChatMessage> findAllByConversationIdOrderByCreatedAtAsc(UUID conversationId);

    List<ChatMessage> findAllByConversationIdAndCreatedAtAfterOrderByCreatedAtAsc(UUID conversationId, Instant after);

    Optional<ChatMessage> findFirstByConversationIdOrderByCreatedAtDesc(UUID conversationId);

    long countByConversationIdAndCreatedAtAfter(UUID conversationId, Instant after);
}
