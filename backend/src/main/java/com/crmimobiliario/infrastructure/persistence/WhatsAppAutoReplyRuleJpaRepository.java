package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.whatsapp.WhatsAppAutoReplyRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WhatsAppAutoReplyRuleJpaRepository extends JpaRepository<WhatsAppAutoReplyRule, UUID> {

    List<WhatsAppAutoReplyRule> findAllByTenantId(UUID tenantId);

    Optional<WhatsAppAutoReplyRule> findByIdAndTenantId(UUID id, UUID tenantId);

    List<WhatsAppAutoReplyRule> findAllByTenantIdAndActiveTrueAndInstanceIdIsNull(UUID tenantId);

    List<WhatsAppAutoReplyRule> findAllByTenantIdAndActiveTrueAndInstanceId(UUID tenantId, UUID instanceId);
}
