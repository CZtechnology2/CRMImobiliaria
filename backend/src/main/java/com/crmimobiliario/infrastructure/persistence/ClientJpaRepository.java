package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.client.Client;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClientJpaRepository extends JpaRepository<Client, UUID> {

    List<Client> findAllByTenantId(UUID tenantId);

    Optional<Client> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<Client> findByTenantIdAndPhone(UUID tenantId, String phone);
}
