package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.lead.LeadAiPropertySuggestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LeadAiPropertySuggestionJpaRepository extends JpaRepository<LeadAiPropertySuggestion, UUID> {

    List<LeadAiPropertySuggestion> findAllByLeadIdOrderByPositionAsc(UUID leadId);

    void deleteAllByLeadId(UUID leadId);
}
