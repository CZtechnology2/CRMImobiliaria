package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.lead.LeadNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LeadNoteJpaRepository extends JpaRepository<LeadNote, UUID> {

    List<LeadNote> findAllByLeadIdOrderByCreatedAtDesc(UUID leadId);
}
