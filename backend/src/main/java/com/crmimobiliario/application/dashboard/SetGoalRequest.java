package com.crmimobiliario.application.dashboard;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record SetGoalRequest(
        @Pattern(regexp = "\\d{4}-\\d{2}") String yearMonth,
        @NotNull @Min(0) @Max(100_000) Integer targetWonCount
) {
}
