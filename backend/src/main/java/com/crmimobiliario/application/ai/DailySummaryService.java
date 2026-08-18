package com.crmimobiliario.application.ai;

import com.crmimobiliario.application.notification.NotificationService;
import com.crmimobiliario.domain.ai.AiSummary;
import com.crmimobiliario.domain.ai.AiSummaryPeriod;
import com.crmimobiliario.domain.lead.LeadStatus;
import com.crmimobiliario.domain.notification.NotificationType;
import com.crmimobiliario.domain.user.Role;
import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.domain.user.UserStatus;
import com.crmimobiliario.infrastructure.persistence.AiSummaryJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import com.crmimobiliario.integrations.ai.AiClient;
import com.crmimobiliario.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Resumo diário/semanal gerado por IA para um tenant (Fase 9). Persistido em
 * {@code ai_summaries} (uma linha por tenant+período+data de referência) para
 * não gerar de novo a cada acesso — tanto o endpoint sob demanda quanto o job
 * agendado ({@link com.crmimobiliario.jobs.AiSummaryJob}) passam por
 * {@link #generateForTenant}, que é idempotente (upsert).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DailySummaryService {

    private static final Set<LeadStatus> EXCLUDED_FOLLOWUP_STATUSES = Set.of(LeadStatus.WON, LeadStatus.LOST, LeadStatus.MERGED);
    private static final int HOT_LEAD_SCORE_THRESHOLD = 70;

    private static final String SYSTEM_PROMPT = """
            Você é um assistente de IA para a gestão de uma imobiliária que \
            usa um CRM. Escreva um resumo executivo curto (um parágrafo, até \
            5 frases) em português, direto e prático, destacando os números \
            mais importantes e qualquer ponto de atenção. Responda APENAS \
            com o texto do resumo, sem saudação nem assinatura.""";

    private final AiSummaryJpaRepository aiSummaryJpaRepository;
    private final LeadJpaRepository leadJpaRepository;
    private final UserJpaRepository userJpaRepository;
    private final AiClient aiClient;
    private final NotificationService notificationService;

    @Transactional
    public AiSummaryResponse getSummary(AuthenticatedUser actor, AiSummaryPeriod period) {
        LocalDate referenceDate = referenceDateFor(period);
        AiSummary summary = aiSummaryJpaRepository.findByTenantIdAndPeriodAndReferenceDate(actor.tenantId(), period, referenceDate)
                .orElseGet(() -> generateForTenant(actor.tenantId(), period, referenceDate, false));
        return toResponse(summary);
    }

    /** Chamado pelo job agendado (sem notificar de novo se já existir um resumo para a data, ver {@code notify}). */
    @Transactional
    public AiSummary generateForTenant(UUID tenantId, AiSummaryPeriod period, LocalDate referenceDate, boolean notify) {
        Instant since = referenceDate.atStartOfDay(ZoneOffset.UTC).toInstant();
        String stats = buildStats(tenantId, since);

        String content;
        try {
            content = aiClient.complete(SYSTEM_PROMPT, stats).trim();
        } catch (RuntimeException ex) {
            log.error("Falha ao gerar resumo de IA ({}) para o tenant {}", period, tenantId, ex);
            content = "Não foi possível gerar o resumo automático agora.";
        }

        AiSummary summary = aiSummaryJpaRepository.findByTenantIdAndPeriodAndReferenceDate(tenantId, period, referenceDate)
                .orElseGet(AiSummary::new);
        summary.setTenantId(tenantId);
        summary.setPeriod(period);
        summary.setReferenceDate(referenceDate);
        summary.setContent(content);
        summary = aiSummaryJpaRepository.save(summary);

        if (notify) {
            notifyAdmins(tenantId, period, content);
        }
        return summary;
    }

    private void notifyAdmins(UUID tenantId, AiSummaryPeriod period, String content) {
        String title = period == AiSummaryPeriod.DAILY ? "Resumo diário do CRM" : "Resumo semanal do CRM";
        List<User> admins = new ArrayList<>();
        admins.addAll(userJpaRepository.findAllByTenantIdAndRoleAndStatus(tenantId, Role.TENANT_ADMIN, UserStatus.ACTIVE));
        admins.addAll(userJpaRepository.findAllByTenantIdAndRoleAndStatus(tenantId, Role.MANAGER, UserStatus.ACTIVE));
        for (User admin : admins) {
            notificationService.create(tenantId, admin.getId(), NotificationType.AI_DAILY_SUMMARY, title, content, null, null);
        }
    }

    private String buildStats(UUID tenantId, Instant since) {
        long leadsCreated = leadJpaRepository.countByTenantIdAndCreatedAtGreaterThanEqual(tenantId, since);
        Map<String, Long> statusCounts = leadJpaRepository.countByStatusSince(tenantId, since).stream()
                .collect(Collectors.toMap(row -> (String) row[0], row -> ((Number) row[1]).longValue()));
        long won = statusCounts.getOrDefault(LeadStatus.WON.name(), 0L);
        long lost = statusCounts.getOrDefault(LeadStatus.LOST.name(), 0L);
        long hotLeads = leadJpaRepository.countByTenantIdAndScoreGreaterThanEqual(tenantId, HOT_LEAD_SCORE_THRESHOLD);
        long pendingFollowUps = leadJpaRepository.findAllByTenantIdAndNextContactAtLessThanEqualAndStatusNotIn(
                tenantId, Instant.now(), EXCLUDED_FOLLOWUP_STATUSES).size();

        return """
                Estatísticas do período:
                - Leads novos: %d
                - Leads ganhos: %d
                - Leads perdidos: %d
                - Leads "quentes" (score >= %d): %d
                - Follow-ups pendentes/atrasados: %d
                """.formatted(leadsCreated, won, lost, HOT_LEAD_SCORE_THRESHOLD, hotLeads, pendingFollowUps);
    }

    private LocalDate referenceDateFor(AiSummaryPeriod period) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        return period == AiSummaryPeriod.WEEKLY ? today.with(DayOfWeek.MONDAY) : today;
    }

    private AiSummaryResponse toResponse(AiSummary summary) {
        return new AiSummaryResponse(summary.getPeriod(), summary.getReferenceDate(), summary.getContent(), summary.getCreatedAt());
    }
}
