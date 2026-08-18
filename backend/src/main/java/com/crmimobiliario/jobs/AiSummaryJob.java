package com.crmimobiliario.jobs;

import com.crmimobiliario.application.ai.DailySummaryService;
import com.crmimobiliario.domain.ai.AiSummaryPeriod;
import com.crmimobiliario.domain.tenant.Tenant;
import com.crmimobiliario.infrastructure.persistence.TenantJpaRepository;
import com.crmimobiliario.infrastructure.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Gera o resumo diário/semanal de IA (Fase 9) de cada tenant no fim do dia
 * (23:55) — não de manhã, de propósito: às 23:55 o dia de referência já está
 * praticamente completo, então o resumo reflete o dia real em vez de "só
 * começou". Às 23:55 de domingo também gera o resumo semanal (referência: a
 * segunda-feira daquela semana). O endpoint sob demanda
 * ({@code DailySummaryService#getSummary}) usa o mesmo mecanismo para
 * "hoje"/"esta semana" ainda em andamento, então não há conflito: uma vez
 * que a meia-noite passa, "hoje" já é outro dia e o cache deste job não é
 * reaproveitado incorretamente.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AiSummaryJob {

    private final TenantJpaRepository tenantJpaRepository;
    private final DailySummaryService dailySummaryService;

    @Scheduled(cron = "0 55 23 * * *", zone = "UTC")
    public void run() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        for (Tenant tenant : tenantJpaRepository.findAll()) {
            try {
                TenantContext.set(tenant.getId());
                dailySummaryService.generateForTenant(tenant.getId(), AiSummaryPeriod.DAILY, today, true);
                if (today.getDayOfWeek() == DayOfWeek.SUNDAY) {
                    dailySummaryService.generateForTenant(tenant.getId(), AiSummaryPeriod.WEEKLY, today.with(DayOfWeek.MONDAY), true);
                }
            } catch (RuntimeException ex) {
                log.error("Falha ao gerar resumo de IA do tenant {}", tenant.getId(), ex);
            } finally {
                TenantContext.clear();
            }
        }
    }
}
