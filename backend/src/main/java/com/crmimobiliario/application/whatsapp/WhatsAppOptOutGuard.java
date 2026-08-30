package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.domain.whatsapp.OptOutSource;
import com.crmimobiliario.domain.whatsapp.WhatsAppOptOut;
import com.crmimobiliario.infrastructure.persistence.WhatsAppOptOutJpaRepository;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Guarda central de "pode enviar para este número?" — chamada por todo
 * caminho de envio automatizado de WhatsApp ({@code WppConnectOutboundSender}
 * para IA/auto-resposta/automação, {@code WhatsAppBulkSendProcessor} para
 * campanha) antes de despachar qualquer mensagem. Também expõe as operações
 * de CRUD usadas pelo {@code WhatsAppOptOutController} (listar, incluir
 * manualmente, remover da lista de bloqueio).
 *
 * Exigência legal para disparo em massa (CDC + LGPD) — a principal causa de
 * banimento de número no WhatsApp é continuar mandando mensagem depois que o
 * contato pediu pra parar.
 */
@Service
@RequiredArgsConstructor
public class WhatsAppOptOutGuard {

    private final WhatsAppOptOutJpaRepository optOutJpaRepository;

    @Transactional(readOnly = true)
    public boolean isOptedOut(UUID tenantId, String phone) {
        return phone != null && !phone.isBlank() && optOutJpaRepository.existsByTenantIdAndPhone(tenantId, phone);
    }

    /** Idempotente: se o número já está na lista, não faz nada (evita violar a constraint única). */
    @Transactional
    public void registerOptOut(UUID tenantId, String phone, String reason, OptOutSource source) {
        if (optOutJpaRepository.existsByTenantIdAndPhone(tenantId, phone)) {
            return;
        }
        WhatsAppOptOut optOut = new WhatsAppOptOut();
        optOut.setTenantId(tenantId);
        optOut.setPhone(phone);
        optOut.setReason(reason);
        optOut.setSource(source);
        optOutJpaRepository.save(optOut);
    }

    @Transactional(readOnly = true)
    public List<WhatsAppOptOutResponse> list(UUID tenantId, String phoneFilter) {
        List<WhatsAppOptOut> optOuts = (phoneFilter == null || phoneFilter.isBlank())
                ? optOutJpaRepository.findAllByTenantIdOrderByCreatedAtDesc(tenantId)
                : optOutJpaRepository.findAllByTenantIdAndPhoneContainingOrderByCreatedAtDesc(tenantId, phoneFilter);
        return optOuts.stream().map(this::toResponse).toList();
    }

    @Transactional
    public WhatsAppOptOutResponse registerManually(UUID tenantId, RegisterOptOutRequest request) {
        String reason = request.reason() != null && !request.reason().isBlank() ? request.reason() : "Incluído manualmente";
        registerOptOut(tenantId, request.phone(), reason, OptOutSource.MANUAL);
        WhatsAppOptOut optOut = optOutJpaRepository.findByTenantIdAndPhone(tenantId, request.phone())
                .orElseThrow(() -> new IllegalStateException("Falha ao registrar opt-out de " + request.phone()));
        return toResponse(optOut);
    }

    @Transactional
    public void remove(UUID id, UUID tenantId) {
        WhatsAppOptOut optOut = optOutJpaRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Descadastro não encontrado"));
        optOutJpaRepository.delete(optOut);
    }

    private WhatsAppOptOutResponse toResponse(WhatsAppOptOut optOut) {
        return new WhatsAppOptOutResponse(optOut.getId(), optOut.getPhone(), optOut.getReason(), optOut.getSource(), optOut.getCreatedAt());
    }
}
