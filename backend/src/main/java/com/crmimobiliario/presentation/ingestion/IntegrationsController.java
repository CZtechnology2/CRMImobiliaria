package com.crmimobiliario.presentation.ingestion;

import com.crmimobiliario.application.ingestion.IngestionLogResponse;
import com.crmimobiliario.application.ingestion.IntegrationsService;
import com.crmimobiliario.application.ingestion.WebhookConfigResponse;
import com.crmimobiliario.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/webhooks/config")
@RequiredArgsConstructor
@Tag(name = "Integrações")
public class IntegrationsController {

    private final IntegrationsService integrationsService;

    @GetMapping
    @PreAuthorize("hasAuthority('INTEGRATIONS_MANAGE')")
    public WebhookConfigResponse getConfig(@AuthenticationPrincipal AuthenticatedUser actor) {
        return integrationsService.getConfig(actor);
    }

    @PostMapping("/regenerate")
    @PreAuthorize("hasAuthority('INTEGRATIONS_MANAGE')")
    public WebhookConfigResponse regenerate(@AuthenticationPrincipal AuthenticatedUser actor) {
        return integrationsService.regenerateToken(actor);
    }

    @GetMapping("/logs")
    @PreAuthorize("hasAuthority('INTEGRATIONS_MANAGE')")
    public List<IngestionLogResponse> logs(@AuthenticationPrincipal AuthenticatedUser actor) {
        return integrationsService.listLogs(actor);
    }
}
