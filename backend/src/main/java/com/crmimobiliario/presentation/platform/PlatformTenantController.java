package com.crmimobiliario.presentation.platform;

import com.crmimobiliario.application.tenant.PlatformTenantService;
import com.crmimobiliario.application.tenant.TenantResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/platform/tenants")
@RequiredArgsConstructor
@Tag(name = "Plataforma", description = "Operações restritas ao administrador da plataforma")
@PreAuthorize("hasAuthority('TENANT_MANAGE')")
public class PlatformTenantController {

    private final PlatformTenantService platformTenantService;

    @GetMapping
    public List<TenantResponse> list() {
        return platformTenantService.listTenants();
    }
}
