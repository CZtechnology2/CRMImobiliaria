package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.lead.LeadActivity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LeadActivityJpaRepository extends JpaRepository<LeadActivity, UUID> {

    List<LeadActivity> findAllByLeadIdOrderByCreatedAtDesc(UUID leadId);
}
