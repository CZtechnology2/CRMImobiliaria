package com.crmimobiliario.application.tenant;

import com.crmimobiliario.infrastructure.persistence.TenantJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Operações restritas ao administrador da plataforma. Tenants não têm
 * tenant_id (são a própria raiz de escopo), então esta consulta
 * legitimamente enxerga todas as imobiliárias cadastradas.
 */
@Service
@RequiredArgsConstructor
public class PlatformTenantService {

    private final TenantJpaRepository tenantJpaRepository;
    private final TenantMapper tenantMapper;

    @Transactional(readOnly = true)
    public List<TenantResponse> listTenants() {
        return tenantJpaRepository.findAll().stream()
                .map(tenantMapper::toResponse)
                .toList();
    }
}
