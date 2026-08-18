package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.whatsapp.WhatsAppBulkRecipient;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface WhatsAppBulkRecipientJpaRepository extends JpaRepository<WhatsAppBulkRecipient, UUID> {

    List<WhatsAppBulkRecipient> findAllByCampaignIdOrderBySentAtAsc(UUID campaignId);
}
