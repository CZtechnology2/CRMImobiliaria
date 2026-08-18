package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.client.ClientAiMemory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ClientAiMemoryJpaRepository extends JpaRepository<ClientAiMemory, UUID> {

    Optional<ClientAiMemory> findByTenantIdAndClientId(UUID tenantId, UUID clientId);
}
