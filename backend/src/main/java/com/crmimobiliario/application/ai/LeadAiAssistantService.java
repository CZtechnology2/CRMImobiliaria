package com.crmimobiliario.application.ai;

import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.integrations.ai.AiClient;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Geração de mensagem assistida por IA (Fase 9) — sempre sob revisão do corretor antes de enviar, nunca disparada sozinha. */
@Service
@RequiredArgsConstructor
public class LeadAiAssistantService {

    private static final String SYSTEM_PROMPT = """
            Você é um assistente de IA para um corretor de imóveis usando um \
            CRM. Gere uma mensagem curta, cordial e profissional em \
            português, pronta para ser enviada por WhatsApp a um lead. \
            Responda APENAS com o texto da mensagem, sem aspas, sem \
            explicações, sem markdown.""";

    private final LeadJpaRepository leadJpaRepository;
    private final AiClient aiClient;

    @Transactional(readOnly = true)
    public GenerateMessageResponse generateMessage(UUID leadId, GenerateMessageRequest request, AuthenticatedUser actor) {
        Lead lead = leadJpaRepository.findByIdAndTenantId(leadId, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Lead não encontrado"));

        String prompt = buildPrompt(lead, request.instruction());
        String message = aiClient.complete(SYSTEM_PROMPT, prompt);
        return new GenerateMessageResponse(message == null ? null : message.trim());
    }

    private String buildPrompt(Lead lead, String instruction) {
        StringBuilder sb = new StringBuilder();
        sb.append("Lead: ").append(lead.getName()).append('\n');
        if (lead.getInterest() != null) sb.append("Interesse: ").append(lead.getInterest()).append('\n');
        if (lead.getCity() != null) sb.append("Cidade: ").append(lead.getCity()).append('\n');
        sb.append("Status atual: ").append(lead.getStatus()).append('\n');
        if (instruction != null && !instruction.isBlank()) {
            sb.append("Instrução do corretor: ").append(instruction).append('\n');
        } else {
            sb.append("Instrução do corretor: gerar uma mensagem de follow-up cordial.\n");
        }
        return sb.toString();
    }
}
