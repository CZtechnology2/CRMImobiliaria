package com.crmimobiliario.application.dashboard;

public record DashboardSummaryResponse(
        long leadsToday,
        long leadsLast7Days,
        double conversionRatePercent,
        Double avgResponseTimeMinutes,
        long leadsWaiting,
        long agentsAvailable,
        long agentsUnavailable,
        long agentsOnline,
        long totalProperties,
        long propertiesAvailable,
        MonthlyGoalResponse monthlyGoal
) {
}
