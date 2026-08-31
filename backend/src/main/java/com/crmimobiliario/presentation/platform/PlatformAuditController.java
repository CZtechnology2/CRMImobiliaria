package com.crmimobiliario.presentation.platform;

import com.crmimobiliario.application.audit.AuditPage;
import com.crmimobiliario.application.audit.AuditQueryService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

/**
 * Auditoria na visão da plataforma: {@code tenantId} nulo enxerga todos os
 * tenants (a política de SELECT de audit_log libera com o contexto de tenant
 * vazio, que é o do PLATFORM_ADMIN).
 */
@RestController
@RequestMapping("/api/v1/platform/audit")
@RequiredArgsConstructor
@Tag(name = "Plataforma")
@PreAuthorize("hasAuthority('TENANT_MANAGE')")
public class PlatformAuditController {

    private final AuditQueryService auditQueryService;

    @GetMapping
    public AuditPage list(
            @RequestParam(required = false) UUID tenantId,
            @RequestParam(required = false) UUID actorUserId,
            @RequestParam(required = false) String resourceType,
            @RequestParam(required = false) UUID resourceId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String requestId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false) Integer limit) {
        return auditQueryService.queryPlatform(new AuditQueryService.Filters(
                actorUserId, resourceType, resourceId, action, requestId, from, to, cursor, limit), tenantId);
    }
}
