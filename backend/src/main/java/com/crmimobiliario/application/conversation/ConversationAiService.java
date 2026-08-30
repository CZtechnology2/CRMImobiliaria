package com.crmimobiliario.application.conversation;

import com.crmimobiliario.application.ai.ConversationSummaryResponse;
import com.crmimobiliario.domain.conversation.Conversation;
import com.crmimobiliario.domain.conversation.ConversationMessage;
import com.crmimobiliario.domain.conversation.MessageDirection;
import com.crmimobiliario.infrastructure.persistence.ConversationJpaRepository;
import com.crmimobiliario.infrastructure.persistence.ConversationMessageJpaRepository;
import com.crmimobiliario.integrations.ai.AiClient;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** Resumo de conversa assistido por IA (Fase 9), gerado sob demanda — não fica em cache/persistido. */
@Service
@RequiredArgsConstructor
public class ConversationAiService {

    private static final String SYSTEM_PROMPT = """
            Você é um assistente de IA para um CRM imobiliário. Resuma a \
            conversa abaixo em até 3 frases, em português, destacando o que \
            o cliente quer e qual é o próximo passo sugerido. Responda \
            APENAS com o texto do resumo.""";

    private final ConversationJpaRepository conversationJpaRepository;
    private final ConversationMessageJpaRepository messageJpaRepository;
    private final AiClient aiClient;

    @Transactional(readOnly = true)
    public ConversationSummaryResponse summarize(UUID conversationId, AuthenticatedUser actor) {
        Conversation conversation = conversationJpaRepository.findByIdAndTenantId(conversationId, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Conversa não encontrada"));

        List<ConversationMessage> messages = messageJpaRepository.findAllByConversationIdOrderByCreatedAtAsc(conversation.getId());
        if (messages.isEmpty()) {
            return new ConversationSummaryResponse("Ainda não há mensagens nesta conversa.");
        }

        String transcript = messages.stream()
                .map(m -> (m.getDirection() == MessageDirection.INBOUND ? "Cliente: " : "Corretor: ") + m.getContent())
                .collect(Collectors.joining("\n"));

        String summary = aiClient.complete(SYSTEM_PROMPT, transcript);
        return new ConversationSummaryResponse(summary == null ? null : summary.trim());
    }
}
