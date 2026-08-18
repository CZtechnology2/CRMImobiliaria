package com.crmimobiliario.application.dashboard;

public record MonthlyGoalResponse(String yearMonth, int targetWonCount, long currentWonCount) {
}
