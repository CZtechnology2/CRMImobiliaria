package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.domain.whatsapp.WhatsAppTemplate;
import com.crmimobiliario.infrastructure.persistence.WhatsAppTemplateJpaRepository;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WhatsAppTemplateService {

    private final WhatsAppTemplateJpaRepository templateJpaRepository;

    @Transactional(readOnly = true)
    public List<WhatsAppTemplateResponse> listTemplates(AuthenticatedUser actor) {
        return templateJpaRepository.findAllByTenantIdOrderByTitleAsc(actor.tenantId()).stream().map(this::toResponse).toList();
    }

    @Transactional
    public WhatsAppTemplateResponse createTemplate(WhatsAppTemplateRequest request, AuthenticatedUser actor) {
        WhatsAppTemplate template = new WhatsAppTemplate();
        template.setTenantId(actor.tenantId());
        template.setTitle(request.title());
        template.setContent(request.content());
        return toResponse(templateJpaRepository.save(template));
    }

    @Transactional
    public WhatsAppTemplateResponse updateTemplate(UUID id, WhatsAppTemplateRequest request, AuthenticatedUser actor) {
        WhatsAppTemplate template = findOwned(id, actor);
        template.setTitle(request.title());
        template.setContent(request.content());
        template.setUpdatedAt(Instant.now());
        return toResponse(templateJpaRepository.save(template));
    }

    @Transactional
    public void deleteTemplate(UUID id, AuthenticatedUser actor) {
        templateJpaRepository.delete(findOwned(id, actor));
    }

    /** Substitui o placeholder {@code {{nome}}} pelo nome do lead. */
    public static String render(String content, String leadName) {
        return content.replace("{{nome}}", leadName != null ? leadName : "");
    }

    private WhatsAppTemplate findOwned(UUID id, AuthenticatedUser actor) {
        return templateJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Template não encontrado"));
    }

    private WhatsAppTemplateResponse toResponse(WhatsAppTemplate template) {
        return new WhatsAppTemplateResponse(template.getId(), template.getTitle(), template.getContent(), template.getCreatedAt(), template.getUpdatedAt());
    }
}
