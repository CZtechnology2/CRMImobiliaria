package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.conversation.ConversationMessage;
import com.crmimobiliario.domain.conversation.MessageDirection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConversationMessageJpaRepository extends JpaRepository<ConversationMessage, UUID> {

    List<ConversationMessage> findAllByConversationIdOrderByCreatedAtAsc(UUID conversationId);

    Optional<ConversationMessage> findFirstByConversationIdOrderByCreatedAtDesc(UUID conversationId);

    Optional<ConversationMessage> findByProviderMessageId(String providerMessageId);

    /** Janela de transcript para o agente de IA — as 20 mais recentes, revertidas para ordem cronológica pelo chamador. */
    List<ConversationMessage> findTop20ByConversationIdOrderByCreatedAtDesc(UUID conversationId);

    /** Teto de segurança contra loop infinito sem humano (ver ConversationAgentProcessor). */
    long countByConversationIdAndDirection(UUID conversationId, MessageDirection direction);
}
