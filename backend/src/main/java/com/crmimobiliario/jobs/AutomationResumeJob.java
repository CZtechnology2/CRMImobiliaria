package com.crmimobiliario.jobs;

import com.crmimobiliario.application.automation.AutomationEngineProcessor;
import com.crmimobiliario.domain.automation.AutomationExecution;
import com.crmimobiliario.domain.automation.AutomationExecutionStatus;
import com.crmimobiliario.domain.tenant.Tenant;
import com.crmimobiliario.infrastructure.persistence.AutomationExecutionJpaRepository;
import com.crmimobiliario.infrastructure.persistence.TenantJpaRepository;
import com.crmimobiliario.infrastructure.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Retoma execuções de automação suspensas por uma ação "esperar tempo"
 * (WAIT). Mesmo padrão de AppointmentReminderJob: RabbitMQ não tem o plugin
 * de delay instalado, então "esperar tempo" é implementado por polling —
 * varre a cada minuto as execuções WAITING cujo resumeAt já venceu.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AutomationResumeJob {

    private final TenantJpaRepository tenantJpaRepository;
    private final AutomationExecutionJpaRepository automationExecutionJpaRepository;
    private final AutomationEngineProcessor automationEngineProcessor;

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void run() {
        Instant now = Instant.now();
        for (Tenant tenant : tenantJpaRepository.findAll()) {
            try {
                TenantContext.set(tenant.getId());
                processTenant(tenant.getId(), now);
            } catch (RuntimeException ex) {
                log.error("Falha ao retomar automações do tenant {}", tenant.getId(), ex);
            } finally {
                TenantContext.clear();
            }
        }
    }

    private void processTenant(UUID tenantId, Instant now) {
        List<AutomationExecution> due = automationExecutionJpaRepository
                .findAllByTenantIdAndStatusAndResumeAtLessThanEqual(tenantId, AutomationExecutionStatus.WAITING, now);
        for (AutomationExecution execution : due) {
            automationEngineProcessor.resume(execution);
        }
    }
}
