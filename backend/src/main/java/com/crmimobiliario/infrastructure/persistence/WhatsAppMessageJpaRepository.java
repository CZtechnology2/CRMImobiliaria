package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.whatsapp.WhatsAppMessage;
import com.crmimobiliario.domain.whatsapp.WhatsAppMessageDirection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WhatsAppMessageJpaRepository extends JpaRepository<WhatsAppMessage, UUID> {

    List<WhatsAppMessage> findAllByConversationIdOrderByCreatedAtAsc(UUID conversationId);

    Optional<WhatsAppMessage> findFirstByConversationIdOrderByCreatedAtDesc(UUID conversationId);

    Optional<WhatsAppMessage> findByProviderMessageId(String providerMessageId);

    /** Janela de transcript para o agente de IA — as 20 mais recentes, revertidas para ordem cronológica pelo chamador. */
    List<WhatsAppMessage> findTop20ByConversationIdOrderByCreatedAtDesc(UUID conversationId);

    /** Teto de segurança contra loop infinito sem humano (ver ConversationAgentProcessor). */
    long countByConversationIdAndDirection(UUID conversationId, WhatsAppMessageDirection direction);
}
