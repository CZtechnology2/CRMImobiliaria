package com.crmimobiliario.application.dashboard;

import java.util.UUID;

public record AgentPerformance(
        UUID userId,
        String userName,
        long assigned,
        long won,
        long lost,
        Double conversionRatePercent,
        Double avgResponseMinutes
) {
}
