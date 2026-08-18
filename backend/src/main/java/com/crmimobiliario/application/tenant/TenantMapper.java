package com.crmimobiliario.application.tenant;

import com.crmimobiliario.domain.tenant.Tenant;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface TenantMapper {

    TenantResponse toResponse(Tenant tenant);
}
