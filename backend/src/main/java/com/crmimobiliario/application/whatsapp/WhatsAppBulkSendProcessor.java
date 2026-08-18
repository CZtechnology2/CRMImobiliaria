package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.whatsapp.BulkCampaignStatus;
import com.crmimobiliario.domain.whatsapp.RecipientStatus;
import com.crmimobiliario.domain.whatsapp.WhatsAppBulkCampaign;
import com.crmimobiliario.domain.whatsapp.WhatsAppBulkRecipient;
import com.crmimobiliario.domain.whatsapp.WhatsAppConversation;
import com.crmimobiliario.domain.whatsapp.WhatsAppInstance;
import com.crmimobiliario.domain.whatsapp.WhatsAppMessage;
import com.crmimobiliario.domain.whatsapp.WhatsAppMessageStatus;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppBulkCampaignJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppBulkRecipientJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppConversationJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppInstanceJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Lógica transacional do disparo em massa, separada do
 * {@code WhatsAppBulkSendListener} pela mesma razão da Fase 5
 * (LeadIngestionListener/Processor): métodos {@code @Transactional} só
 * funcionam via proxy do Spring quando chamados de um bean *diferente* do
 * chamador — nunca via {@code this} dentro da própria classe.
 */
@Service
@RequiredArgsConstructor
public class WhatsAppBulkSendProcessor {

    private final WhatsAppBulkCampaignJpaRepository campaignJpaRepository;
    private final WhatsAppBulkRecipientJpaRepository recipientJpaRepository;
    private final WhatsAppInstanceJpaRepository instanceJpaRepository;
    private final WhatsAppConversationJpaRepository conversationJpaRepository;
    private final LeadJpaRepository leadJpaRepository;
    private final WhatsAppOutboundMessageSender outboundMessageSender;

    @Transactional
    public void markRunning(UUID campaignId) {
        campaignJpaRepository.findById(campaignId).ifPresent(campaign -> {
            campaign.setStatus(BulkCampaignStatus.RUNNING);
            campaignJpaRepository.save(campaign);
        });
    }

    @Transactional(readOnly = true)
    public List<WhatsAppBulkRecipient> loadPendingRecipients(UUID campaignId) {
        return recipientJpaRepository.findAllByCampaignIdOrderBySentAtAsc(campaignId).stream()
                .filter(r -> r.getStatus() == RecipientStatus.PENDING)
                .toList();
    }

    @Transactional
    public void sendToRecipient(UUID campaignId, UUID recipientId) {
        Optional<WhatsAppBulkCampaign> campaignOpt = campaignJpaRepository.findById(campaignId);
        Optional<WhatsAppBulkRecipient> recipientOpt = recipientJpaRepository.findById(recipientId);
        if (campaignOpt.isEmpty() || recipientOpt.isEmpty()) {
            return;
        }
        WhatsAppBulkCampaign campaign = campaignOpt.get();
        WhatsAppBulkRecipient recipient = recipientOpt.get();
        WhatsAppInstance instance = instanceJpaRepository.findById(campaign.getInstanceId()).orElse(null);
        if (instance == null) {
            recipient.setStatus(RecipientStatus.FAILED);
            recipient.setErrorMessage("Instância não encontrada");
            recipientJpaRepository.save(recipient);
            campaign.setFailedCount(campaign.getFailedCount() + 1);
            campaignJpaRepository.save(campaign);
            return;
        }

        String personalizedText = recipient.getLeadId() != null
                ? WhatsAppTemplateService.render(campaign.getMessageContent(), leadName(recipient.getLeadId()))
                : campaign.getMessageContent();

        WhatsAppConversation conversation = findOrCreateConversation(instance, recipient);
        WhatsAppMessage message = outboundMessageSender.send(instance, conversation, personalizedText, null, false);

        if (message.getStatus() == WhatsAppMessageStatus.SENT) {
            recipient.setStatus(RecipientStatus.SENT);
            recipient.setSentAt(Instant.now());
            campaign.setSentCount(campaign.getSentCount() + 1);
        } else {
            recipient.setStatus(RecipientStatus.FAILED);
            recipient.setErrorMessage("Falha ao enviar mensagem via WPPConnect");
            campaign.setFailedCount(campaign.getFailedCount() + 1);
        }
        recipientJpaRepository.save(recipient);
        campaignJpaRepository.save(campaign);
    }

    @Transactional
    public void markCompleted(UUID campaignId) {
        campaignJpaRepository.findById(campaignId).ifPresent(campaign -> {
            campaign.setStatus(BulkCampaignStatus.COMPLETED);
            campaign.setCompletedAt(Instant.now());
            campaignJpaRepository.save(campaign);
        });
    }

    private WhatsAppConversation findOrCreateConversation(WhatsAppInstance instance, WhatsAppBulkRecipient recipient) {
        return conversationJpaRepository.findByInstanceIdAndContactPhone(instance.getId(), recipient.getPhone())
                .orElseGet(() -> {
                    WhatsAppConversation created = new WhatsAppConversation();
                    created.setTenantId(instance.getTenantId());
                    created.setInstanceId(instance.getId());
                    created.setContactPhone(recipient.getPhone());
                    created.setLeadId(recipient.getLeadId());
                    return conversationJpaRepository.save(created);
                });
    }

    private String leadName(UUID leadId) {
        return leadJpaRepository.findById(leadId).map(Lead::getName).orElse(null);
    }
}
