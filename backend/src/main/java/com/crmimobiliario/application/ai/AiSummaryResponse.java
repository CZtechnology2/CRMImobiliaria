package com.crmimobiliario.application.ai;

import com.crmimobiliario.domain.ai.AiSummaryPeriod;

import java.time.Instant;
import java.time.LocalDate;

public record AiSummaryResponse(AiSummaryPeriod period, LocalDate referenceDate, String content, Instant createdAt) {
}
