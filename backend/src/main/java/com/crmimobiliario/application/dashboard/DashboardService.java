package com.crmimobiliario.application.dashboard;

import com.crmimobiliario.domain.dashboard.TenantGoal;
import com.crmimobiliario.domain.lead.LeadStatus;
import com.crmimobiliario.domain.pipeline.PipelineStage;
import com.crmimobiliario.domain.property.PropertyStatus;
import com.crmimobiliario.domain.user.Role;
import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.domain.user.UserStatus;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.PipelineStageJpaRepository;
import com.crmimobiliario.infrastructure.persistence.PropertyJpaRepository;
import com.crmimobiliario.infrastructure.persistence.TenantGoalJpaRepository;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import com.crmimobiliario.realtime.PresenceRegistry;
import com.crmimobiliario.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final LeadJpaRepository leadJpaRepository;
    private final PropertyJpaRepository propertyJpaRepository;
    private final UserJpaRepository userJpaRepository;
    private final PipelineStageJpaRepository pipelineStageJpaRepository;
    private final TenantGoalJpaRepository tenantGoalJpaRepository;
    private final PresenceRegistry presenceRegistry;

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary(AuthenticatedUser actor) {
        UUID tenantId = actor.tenantId();
        Instant now = Instant.now();
        Instant todayStart = now.truncatedTo(ChronoUnit.DAYS);
        Instant sevenDaysAgo = now.minus(7, ChronoUnit.DAYS);
        Instant thirtyDaysAgo = now.minus(30, ChronoUnit.DAYS);

        long leadsToday = leadJpaRepository.countByTenantIdAndCreatedAtGreaterThanEqual(tenantId, todayStart);
        long leadsLast7Days = leadJpaRepository.countByTenantIdAndCreatedAtGreaterThanEqual(tenantId, sevenDaysAgo);
        long leadsWaiting = leadJpaRepository.countByTenantIdAndStatus(tenantId, LeadStatus.NEW);

        Map<String, Long> statusCounts = toCountMap(leadJpaRepository.countByStatusSince(tenantId, thirtyDaysAgo));
        long won = statusCounts.getOrDefault(LeadStatus.WON.name(), 0L);
        long lost = statusCounts.getOrDefault(LeadStatus.LOST.name(), 0L);
        double conversionRatePercent = (won + lost) == 0 ? 0.0 : (won * 100.0) / (won + lost);

        Double avgResponseSeconds = leadJpaRepository.averageResponseSecondsSince(tenantId, thirtyDaysAgo);
        Double avgResponseMinutes = avgResponseSeconds == null ? null : avgResponseSeconds / 60.0;

        long agentsAvailable = userJpaRepository.countByTenantIdAndRoleAndStatusAndAvailableForDistribution(
                tenantId, Role.AGENT, UserStatus.ACTIVE, true);
        long agentsUnavailable = userJpaRepository.countByTenantIdAndRoleAndStatusAndAvailableForDistribution(
                tenantId, Role.AGENT, UserStatus.ACTIVE, false);

        java.util.Set<UUID> onlineUserIds = presenceRegistry.onlineUserIds(tenantId);
        long agentsOnline = userJpaRepository.findAllByTenantIdAndRoleAndStatus(tenantId, Role.AGENT, UserStatus.ACTIVE).stream()
                .filter(u -> onlineUserIds.contains(u.getId()))
                .count();

        long totalProperties = propertyJpaRepository.countByTenantId(tenantId);
        long propertiesAvailable = propertyJpaRepository.countByTenantIdAndStatus(tenantId, PropertyStatus.AVAILABLE);

        MonthlyGoalResponse monthlyGoal = getGoalInternal(tenantId, YearMonth.now().toString());

        return new DashboardSummaryResponse(
                leadsToday, leadsLast7Days, conversionRatePercent, avgResponseMinutes, leadsWaiting,
                agentsAvailable, agentsUnavailable, agentsOnline, totalProperties, propertiesAvailable, monthlyGoal);
    }

    @Transactional(readOnly = true)
    public DashboardChartsResponse getCharts(AuthenticatedUser actor, int days) {
        UUID tenantId = actor.tenantId();
        Instant since = Instant.now().minus(days, ChronoUnit.DAYS);

        List<NamedCount> leadsBySource = leadJpaRepository.countBySourceSince(tenantId, since).stream()
                .map(row -> new NamedCount((String) row[0], ((Number) row[1]).longValue()))
                .sorted(Comparator.comparingLong(NamedCount::count).reversed())
                .toList();

        List<NamedCount> leadsByStatus = leadJpaRepository.countByStatusSince(tenantId, since).stream()
                .map(row -> new NamedCount((String) row[0], ((Number) row[1]).longValue()))
                .sorted(Comparator.comparingLong(NamedCount::count).reversed())
                .toList();

        List<FunnelStageCount> funnel = buildFunnel(tenantId);
        List<AgentPerformance> agentPerformance = buildAgentPerformance(tenantId, since);
        List<AgentPerformance> ranking = agentPerformance.stream()
                .sorted(Comparator.comparingLong(AgentPerformance::won).reversed())
                .toList();

        List<HeatmapCell> heatmap = leadJpaRepository.heatmapSince(tenantId, since).stream()
                .map(row -> new HeatmapCell(((Number) row[0]).intValue(), ((Number) row[1]).intValue(), ((Number) row[2]).longValue()))
                .toList();

        return new DashboardChartsResponse(leadsBySource, leadsByStatus, funnel, agentPerformance, ranking, heatmap);
    }

    @Transactional
    public MonthlyGoalResponse setGoal(SetGoalRequest request, AuthenticatedUser actor) {
        String yearMonth = request.yearMonth() != null ? request.yearMonth() : YearMonth.now().toString();
        TenantGoal goal = tenantGoalJpaRepository.findByTenantIdAndYearMonth(actor.tenantId(), yearMonth)
                .orElseGet(() -> {
                    TenantGoal created = new TenantGoal();
                    created.setTenantId(actor.tenantId());
                    created.setYearMonth(yearMonth);
                    return created;
                });
        goal.setTargetWonCount(request.targetWonCount());
        goal.setUpdatedAt(Instant.now());
        tenantGoalJpaRepository.save(goal);
        return getGoalInternal(actor.tenantId(), yearMonth);
    }

    @Transactional(readOnly = true)
    public MonthlyGoalResponse getGoal(AuthenticatedUser actor, String yearMonth) {
        return getGoalInternal(actor.tenantId(), yearMonth != null ? yearMonth : YearMonth.now().toString());
    }

    private MonthlyGoalResponse getGoalInternal(UUID tenantId, String yearMonth) {
        int target = tenantGoalJpaRepository.findByTenantIdAndYearMonth(tenantId, yearMonth)
                .map(TenantGoal::getTargetWonCount)
                .orElse(0);
        Instant monthStart = YearMonth.parse(yearMonth).atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        long currentWonCount = leadJpaRepository.countByTenantIdAndStatusAndUpdatedAtGreaterThanEqual(
                tenantId, LeadStatus.WON, monthStart);
        return new MonthlyGoalResponse(yearMonth, target, currentWonCount);
    }

    private List<FunnelStageCount> buildFunnel(UUID tenantId) {
        List<PipelineStage> stages = pipelineStageJpaRepository.findAllByTenantIdOrderByPositionAsc(tenantId);
        Map<UUID, Long> countsByStage = new HashMap<>();
        for (Object[] row : leadJpaRepository.countByStageForFunnel(tenantId)) {
            if (row[0] == null) continue;
            countsByStage.put((UUID) row[0], ((Number) row[1]).longValue());
        }
        return stages.stream()
                .map(stage -> new FunnelStageCount(stage.getId(), stage.getName(), stage.getPosition(),
                        countsByStage.getOrDefault(stage.getId(), 0L)))
                .toList();
    }

    /** Também usado pelo LeadAiInsightProcessor (Fase 9) como contexto para a sugestão de corretor. */
    public List<AgentPerformance> buildAgentPerformance(UUID tenantId, Instant since) {
        Map<UUID, long[]> countsByAgent = new LinkedHashMap<>();
        for (Object[] row : leadJpaRepository.countByAgentAndStatusSince(tenantId, since)) {
            UUID userId = (UUID) row[0];
            String status = (String) row[1];
            long count = ((Number) row[2]).longValue();
            long[] counts = countsByAgent.computeIfAbsent(userId, k -> new long[3]);
            counts[0] += count;
            if (LeadStatus.WON.name().equals(status)) counts[1] += count;
            if (LeadStatus.LOST.name().equals(status)) counts[2] += count;
        }

        Map<UUID, Double> avgResponseByAgent = new HashMap<>();
        for (Object[] row : leadJpaRepository.averageResponseSecondsByAgentSince(tenantId, since)) {
            UUID userId = (UUID) row[0];
            avgResponseByAgent.put(userId, row[1] == null ? null : ((Number) row[1]).doubleValue());
        }

        Map<UUID, String> userNames = userJpaRepository.findAllById(countsByAgent.keySet()).stream()
                .collect(Collectors.toMap(User::getId, User::getName));

        return countsByAgent.entrySet().stream()
                .map(entry -> {
                    UUID userId = entry.getKey();
                    long[] counts = entry.getValue();
                    long assigned = counts[0];
                    long won = counts[1];
                    long lost = counts[2];
                    Double conversion = (won + lost) == 0 ? null : (won * 100.0) / (won + lost);
                    Double avgSeconds = avgResponseByAgent.get(userId);
                    Double avgMinutes = avgSeconds == null ? null : avgSeconds / 60.0;
                    return new AgentPerformance(userId, userNames.getOrDefault(userId, "—"), assigned, won, lost, conversion, avgMinutes);
                })
                .sorted(Comparator.comparingLong(AgentPerformance::assigned).reversed())
                .toList();
    }

    private Map<String, Long> toCountMap(List<Object[]> rows) {
        Map<String, Long> map = new HashMap<>();
        for (Object[] row : rows) {
            map.put((String) row[0], ((Number) row[1]).longValue());
        }
        return map;
    }
}
