package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.domain.whatsapp.WhatsAppAutoReplyRule;
import com.crmimobiliario.infrastructure.persistence.WhatsAppAutoReplyRuleJpaRepository;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WhatsAppAutoReplyService {

    private final WhatsAppAutoReplyRuleJpaRepository ruleJpaRepository;

    @Transactional(readOnly = true)
    public List<WhatsAppAutoReplyRuleResponse> listRules(AuthenticatedUser actor) {
        return ruleJpaRepository.findAllByTenantId(actor.tenantId()).stream().map(this::toResponse).toList();
    }

    @Transactional
    public WhatsAppAutoReplyRuleResponse createRule(WhatsAppAutoReplyRuleRequest request, AuthenticatedUser actor) {
        validate(request);
        WhatsAppAutoReplyRule rule = new WhatsAppAutoReplyRule();
        rule.setTenantId(actor.tenantId());
        applyRequest(rule, request);
        return toResponse(ruleJpaRepository.save(rule));
    }

    @Transactional
    public WhatsAppAutoReplyRuleResponse updateRule(UUID id, WhatsAppAutoReplyRuleRequest request, AuthenticatedUser actor) {
        validate(request);
        WhatsAppAutoReplyRule rule = findOwned(id, actor);
        applyRequest(rule, request);
        rule.setUpdatedAt(Instant.now());
        return toResponse(ruleJpaRepository.save(rule));
    }

    @Transactional
    public void deleteRule(UUID id, AuthenticatedUser actor) {
        ruleJpaRepository.delete(findOwned(id, actor));
    }

    private void validate(WhatsAppAutoReplyRuleRequest request) {
        if (request.triggerType() == com.crmimobiliario.domain.whatsapp.AutoReplyTriggerType.KEYWORD
                && (request.keyword() == null || request.keyword().isBlank())) {
            throw new BusinessException("Informe a palavra-chave para regras do tipo KEYWORD");
        }
    }

    private void applyRequest(WhatsAppAutoReplyRule rule, WhatsAppAutoReplyRuleRequest request) {
        rule.setInstanceId(request.instanceId());
        rule.setTriggerType(request.triggerType());
        rule.setKeyword(request.keyword());
        rule.setResponseMessage(request.responseMessage());
        rule.setActive(request.active());
    }

    private WhatsAppAutoReplyRule findOwned(UUID id, AuthenticatedUser actor) {
        return ruleJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Regra de resposta automática não encontrada"));
    }

    private WhatsAppAutoReplyRuleResponse toResponse(WhatsAppAutoReplyRule rule) {
        return new WhatsAppAutoReplyRuleResponse(
                rule.getId(), rule.getInstanceId(), rule.getTriggerType(), rule.getKeyword(),
                rule.getResponseMessage(), rule.isActive(), rule.getCreatedAt(), rule.getUpdatedAt());
    }
}
