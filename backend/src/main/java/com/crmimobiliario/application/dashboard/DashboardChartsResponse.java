package com.crmimobiliario.application.dashboard;

import java.util.List;

public record DashboardChartsResponse(
        List<NamedCount> leadsBySource,
        List<NamedCount> leadsByStatus,
        List<FunnelStageCount> funnel,
        List<AgentPerformance> agentPerformance,
        List<AgentPerformance> ranking,
        List<HeatmapCell> heatmap
) {
}
