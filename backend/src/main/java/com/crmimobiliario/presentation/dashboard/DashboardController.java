package com.crmimobiliario.presentation.dashboard;

import com.crmimobiliario.application.ai.AiSummaryResponse;
import com.crmimobiliario.application.ai.DailySummaryService;
import com.crmimobiliario.application.dashboard.DashboardChartsResponse;
import com.crmimobiliario.application.dashboard.DashboardService;
import com.crmimobiliario.application.dashboard.DashboardSummaryResponse;
import com.crmimobiliario.application.dashboard.MonthlyGoalResponse;
import com.crmimobiliario.application.dashboard.SetGoalRequest;
import com.crmimobiliario.domain.ai.AiSummaryPeriod;
import com.crmimobiliario.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard")
public class DashboardController {

    private final DashboardService dashboardService;
    private final DailySummaryService dailySummaryService;

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('LEAD_VIEW')")
    public DashboardSummaryResponse summary(@AuthenticationPrincipal AuthenticatedUser actor) {
        return dashboardService.getSummary(actor);
    }

    @GetMapping("/charts")
    @PreAuthorize("hasAuthority('LEAD_VIEW')")
    public DashboardChartsResponse charts(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(defaultValue = "30") int days) {
        return dashboardService.getCharts(actor, days);
    }

    @GetMapping("/goal")
    @PreAuthorize("hasAuthority('LEAD_VIEW')")
    public MonthlyGoalResponse goal(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(required = false) String yearMonth) {
        return dashboardService.getGoal(actor, yearMonth);
    }

    @PutMapping("/goal")
    @PreAuthorize("hasAuthority('DASHBOARD_MANAGE')")
    public MonthlyGoalResponse setGoal(
            @Valid @RequestBody SetGoalRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return dashboardService.setGoal(request, actor);
    }

    @GetMapping("/ai/summary")
    @PreAuthorize("hasAuthority('LEAD_VIEW')")
    public AiSummaryResponse aiSummary(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(defaultValue = "DAILY") AiSummaryPeriod period) {
        return dailySummaryService.getSummary(actor, period);
    }
}
