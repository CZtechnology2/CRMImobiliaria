package com.crmimobiliario.jobs;

import com.crmimobiliario.application.notification.NotificationService;
import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.lead.LeadStatus;
import com.crmimobiliario.domain.notification.NotificationType;
import com.crmimobiliario.domain.tenant.Tenant;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.TenantJpaRepository;
import com.crmimobiliario.infrastructure.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * Varre, a cada 15 minutos, os leads de todos os tenants cujo
 * `nextContactAt` já venceu e ainda não têm dono de negócio fechado (ganho,
 * perdido ou mesclado), disparando um alerta em-app para o responsável.
 * Deduplicado por 12h para não reenviar o mesmo alerta a cada execução.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class FollowUpAlertJob {

    private static final Set<LeadStatus> EXCLUDED_STATUSES = Set.of(LeadStatus.WON, LeadStatus.LOST, LeadStatus.MERGED);
    private static final Duration DEDUP_WINDOW = Duration.ofHours(12);

    private final TenantJpaRepository tenantJpaRepository;
    private final LeadJpaRepository leadJpaRepository;
    private final NotificationService notificationService;

    @Scheduled(fixedDelay = 900_000, initialDelay = 60_000)
    public void run() {
        Instant now = Instant.now();
        for (Tenant tenant : tenantJpaRepository.findAll()) {
            try {
                TenantContext.set(tenant.getId());
                processTenant(tenant.getId(), now);
            } catch (RuntimeException ex) {
                log.error("Falha ao processar alertas de follow-up do tenant {}", tenant.getId(), ex);
            } finally {
                TenantContext.clear();
            }
        }
    }

    private void processTenant(java.util.UUID tenantId, Instant now) {
        List<Lead> due = leadJpaRepository.findAllByTenantIdAndNextContactAtLessThanEqualAndStatusNotIn(tenantId, now, EXCLUDED_STATUSES);
        Instant since = now.minus(DEDUP_WINDOW);

        for (Lead lead : due) {
            if (lead.getResponsibleUserId() == null) {
                continue;
            }
            if (notificationService.alreadyNotifiedRecently(tenantId, lead.getId(), NotificationType.FOLLOWUP_DUE, since)) {
                continue;
            }
            notificationService.create(tenantId, lead.getResponsibleUserId(), NotificationType.FOLLOWUP_DUE,
                    "Follow-up pendente", "O contato com \"" + lead.getName() + "\" está atrasado", lead.getId(), null);
        }
    }
}
