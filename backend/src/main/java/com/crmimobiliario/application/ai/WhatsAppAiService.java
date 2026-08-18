package com.crmimobiliario.application.ai;

import com.crmimobiliario.domain.whatsapp.WhatsAppConversation;
import com.crmimobiliario.domain.whatsapp.WhatsAppMessage;
import com.crmimobiliario.domain.whatsapp.WhatsAppMessageDirection;
import com.crmimobiliario.infrastructure.persistence.WhatsAppConversationJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppMessageJpaRepository;
import com.crmimobiliario.integrations.ai.AiClient;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** Resumo de conversa de WhatsApp assistido por IA (Fase 9), gerado sob demanda — não fica em cache/persistido. */
@Service
@RequiredArgsConstructor
public class WhatsAppAiService {

    private static final String SYSTEM_PROMPT = """
            Você é um assistente de IA para um CRM imobiliário. Resuma a \
            conversa de WhatsApp abaixo em até 3 frases, em português, \
            destacando o que o cliente quer e qual é o próximo passo \
            sugerido. Responda APENAS com o texto do resumo.""";

    private final WhatsAppConversationJpaRepository conversationJpaRepository;
    private final WhatsAppMessageJpaRepository messageJpaRepository;
    private final AiClient aiClient;

    @Transactional(readOnly = true)
    public ConversationSummaryResponse summarize(UUID conversationId, AuthenticatedUser actor) {
        WhatsAppConversation conversation = conversationJpaRepository.findByIdAndTenantId(conversationId, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Conversa não encontrada"));

        List<WhatsAppMessage> messages = messageJpaRepository.findAllByConversationIdOrderByCreatedAtAsc(conversation.getId());
        if (messages.isEmpty()) {
            return new ConversationSummaryResponse("Ainda não há mensagens nesta conversa.");
        }

        String transcript = messages.stream()
                .map(m -> (m.getDirection() == WhatsAppMessageDirection.INBOUND ? "Cliente: " : "Corretor: ") + m.getContent())
                .collect(Collectors.joining("\n"));

        String summary = aiClient.complete(SYSTEM_PROMPT, transcript);
        return new ConversationSummaryResponse(summary == null ? null : summary.trim());
    }
}
