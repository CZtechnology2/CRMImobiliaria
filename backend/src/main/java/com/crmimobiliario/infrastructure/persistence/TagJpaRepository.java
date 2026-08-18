package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.lead.Tag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TagJpaRepository extends JpaRepository<Tag, UUID> {

    List<Tag> findAllByTenantId(UUID tenantId);

    Optional<Tag> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<Tag> findByTenantIdAndNameIgnoreCase(UUID tenantId, String name);
}
