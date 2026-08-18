package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.attachment.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttachmentJpaRepository extends JpaRepository<Attachment, UUID> {

    List<Attachment> findAllByLeadIdOrderByCreatedAtDesc(UUID leadId);

    List<Attachment> findAllByPropertyIdOrderByPositionAscCreatedAtAsc(UUID propertyId);

    Optional<Attachment> findByIdAndTenantId(UUID id, UUID tenantId);
}
