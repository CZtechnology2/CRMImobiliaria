package com.crmimobiliario.application.ingestion;

import com.crmimobiliario.application.lead.LeadRequest;
import com.crmimobiliario.application.lead.LeadResponse;
import com.crmimobiliario.application.lead.LeadService;
import com.crmimobiliario.domain.ingestion.IngestionStatus;
import com.crmimobiliario.domain.ingestion.LeadIngestionLog;
import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.lead.LeadActivity;
import com.crmimobiliario.domain.lead.LeadActivityType;
import com.crmimobiliario.domain.lead.LeadStatus;
import com.crmimobiliario.infrastructure.persistence.LeadActivityJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadIngestionLogJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Lógica de negócio da ingestão assíncrona, separada do {@code @RabbitListener}
 * para que cada método rode em sua própria transação através do proxy Spring
 * (chamar métodos @Transactional de dentro da mesma classe não é interceptado
 * pelo AOP — por isso o listener, em outra classe, apenas orquestra).
 */
@Service
@RequiredArgsConstructor
public class LeadIngestionProcessor {

    private final LeadJpaRepository leadJpaRepository;
    private final LeadActivityJpaRepository leadActivityJpaRepository;
    private final LeadIngestionLogJpaRepository ingestionLogJpaRepository;
    private final LeadService leadService;

    @Transactional(readOnly = true)
    public Optional<Lead> findDuplicate(UUID tenantId, String email, String phone) {
        if (email != null && !email.isBlank()) {
            Optional<Lead> byEmail = leadJpaRepository.findFirstByTenantIdAndEmailAndStatusNotOrderByCreatedAtDesc(
                    tenantId, email, LeadStatus.MERGED);
            if (byEmail.isPresent()) {
                return byEmail;
            }
        }
        if (phone != null && !phone.isBlank()) {
            return leadJpaRepository.findFirstByTenantIdAndPhoneAndStatusNotOrderByCreatedAtDesc(tenantId, phone, LeadStatus.MERGED);
        }
        return Optional.empty();
    }

    @Transactional
    public void markDuplicate(LeadIngestionMessage message, Lead existingLead) {
        LeadActivity activity = new LeadActivity();
        activity.setTenantId(existingLead.getTenantId());
        activity.setLeadId(existingLead.getId());
        activity.setType(LeadActivityType.DUPLICATE_RECEIVED);
        activity.setDescription("Novo contato recebido via " + message.source()
                + " (mesmo e-mail/telefone de um lead já existente)");
        activity.setActorUserId(null);
        leadActivityJpaRepository.save(activity);

        updateLog(message.ingestionLogId(), IngestionStatus.DUPLICATE, existingLead.getId(), null);
    }

    @Transactional
    public UUID createLeadFromMessage(LeadIngestionMessage message) {
        LeadRequest request = new LeadRequest(
                message.name(), message.email(), message.phone(), message.source(), message.channel(), null,
                null, null, null, message.interest(), message.city(), message.state(),
                null, null, null, null, null, null, null, null, null);
        AuthenticatedUser systemActor = new AuthenticatedUser(null, message.tenantId(), "WEBHOOK", null, "Integração automática");
        LeadResponse response = leadService.createLead(request, systemActor);

        updateLog(message.ingestionLogId(), IngestionStatus.PROCESSED, response.id(), null);
        return response.id();
    }

    @Transactional
    public void markFailed(UUID ingestionLogId, String errorMessage) {
        String truncated = errorMessage != null && errorMessage.length() > 1000 ? errorMessage.substring(0, 1000) : errorMessage;
        updateLog(ingestionLogId, IngestionStatus.FAILED, null, truncated);
    }

    private void updateLog(UUID ingestionLogId, IngestionStatus status, UUID leadId, String errorMessage) {
        ingestionLogJpaRepository.findById(ingestionLogId).ifPresent(log -> {
            log.setStatus(status);
            log.setLeadId(leadId);
            log.setErrorMessage(errorMessage);
            log.setProcessedAt(Instant.now());
            ingestionLogJpaRepository.save(log);
        });
    }
}
