package com.crmimobiliario.application.ingestion;

import com.crmimobiliario.domain.tenant.Tenant;
import com.crmimobiliario.infrastructure.persistence.LeadIngestionLogJpaRepository;
import com.crmimobiliario.infrastructure.persistence.TenantJpaRepository;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.TokenGenerator;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class IntegrationsService {

    private final TenantJpaRepository tenantJpaRepository;
    private final LeadIngestionLogJpaRepository ingestionLogJpaRepository;

    @Transactional(readOnly = true)
    public WebhookConfigResponse getConfig(AuthenticatedUser actor) {
        return new WebhookConfigResponse(findTenant(actor).getWebhookToken());
    }

    @Transactional
    public WebhookConfigResponse regenerateToken(AuthenticatedUser actor) {
        Tenant tenant = findTenant(actor);
        tenant.setWebhookToken(TokenGenerator.generate());
        tenant.setUpdatedAt(Instant.now());
        tenantJpaRepository.save(tenant);
        return new WebhookConfigResponse(tenant.getWebhookToken());
    }

    @Transactional(readOnly = true)
    public List<IngestionLogResponse> listLogs(AuthenticatedUser actor) {
        return ingestionLogJpaRepository.findTop50ByTenantIdOrderByCreatedAtDesc(actor.tenantId()).stream()
                .map(logEntry -> new IngestionLogResponse(
                        logEntry.getId(), logEntry.getSource().name(), logEntry.getIntegration().name(),
                        logEntry.getStatus().name(), logEntry.getErrorMessage(), logEntry.getLeadId(),
                        logEntry.getCreatedAt(), logEntry.getProcessedAt()))
                .toList();
    }

    private Tenant findTenant(AuthenticatedUser actor) {
        return tenantJpaRepository.findById(actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tenant não encontrado"));
    }
}
