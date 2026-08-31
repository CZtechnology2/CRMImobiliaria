package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.application.audit.AuditService;
import com.crmimobiliario.application.lead.EntityRef;
import com.crmimobiliario.domain.audit.AuditAction;
import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.whatsapp.BulkCampaignStatus;
import com.crmimobiliario.domain.whatsapp.RecipientStatus;
import com.crmimobiliario.domain.whatsapp.WhatsAppBulkCampaign;
import com.crmimobiliario.domain.whatsapp.WhatsAppBulkRecipient;
import com.crmimobiliario.domain.conversation.ChannelInstance;
import com.crmimobiliario.domain.whatsapp.WhatsAppTemplate;
import com.crmimobiliario.infrastructure.persistence.ChannelInstanceJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppBulkCampaignJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppBulkRecipientJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppTemplateJpaRepository;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Cria campanhas de disparo em massa e devolve na hora (o envio de fato
 * acontece de forma assíncrona pela fila, um destinatário por vez com atraso
 * entre cada envio — ver WhatsAppBulkSendListener/Processor). Sem cache de
 * limite diário entre campanhas: o atraso configurável entre envios é o único
 * mecanismo anti-ban desta fase, já que o próprio WPPConnect não impõe
 * nenhum limite no lado do servidor.
 */
@Service
@RequiredArgsConstructor
public class WhatsAppBulkCampaignService {

    private final WhatsAppBulkCampaignJpaRepository campaignJpaRepository;
    private final WhatsAppBulkRecipientJpaRepository recipientJpaRepository;
    private final ChannelInstanceJpaRepository instanceJpaRepository;
    private final WhatsAppTemplateJpaRepository templateJpaRepository;
    private final AuditService auditService;
    private final LeadJpaRepository leadJpaRepository;
    private final WhatsAppBulkSendPublisher bulkSendPublisher;

    @Transactional(readOnly = true)
    public List<WhatsAppBulkCampaignResponse> listCampaigns(AuthenticatedUser actor) {
        return campaignJpaRepository.findAllByTenantIdOrderByCreatedAtDesc(actor.tenantId()).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public WhatsAppBulkCampaignDetailResponse getCampaign(UUID id, AuthenticatedUser actor) {
        WhatsAppBulkCampaign campaign = findOwned(id, actor);
        List<WhatsAppBulkRecipientResponse> recipients = toRecipientResponses(
                recipientJpaRepository.findAllByCampaignIdOrderBySentAtAsc(campaign.getId()));
        return new WhatsAppBulkCampaignDetailResponse(toResponse(campaign), recipients);
    }

    @Transactional
    public WhatsAppBulkCampaignResponse createCampaign(CreateBulkCampaignRequest request, AuthenticatedUser actor) {
        ChannelInstance instance = instanceJpaRepository.findByIdAndTenantId(request.instanceId(), actor.tenantId())
                .orElseThrow(() -> new BusinessException("Instância informada não pertence ao seu tenant"));

        String messageContent = resolveMessageContent(request, actor);

        List<Lead> leads = leadJpaRepository.findAllById(request.leadIds());
        List<Lead> validLeads = leads.stream()
                .filter(lead -> lead.getTenantId().equals(actor.tenantId()) && lead.getPhone() != null && !lead.getPhone().isBlank())
                .toList();
        if (validLeads.isEmpty()) {
            throw new BusinessException("Nenhum dos leads selecionados possui telefone cadastrado");
        }

        WhatsAppBulkCampaign campaign = new WhatsAppBulkCampaign();
        campaign.setTenantId(actor.tenantId());
        campaign.setInstanceId(instance.getId());
        campaign.setName(request.name());
        campaign.setMessageContent(messageContent);
        campaign.setStatus(BulkCampaignStatus.QUEUED);
        campaign.setTotalRecipients(validLeads.size());
        campaign.setCreatedByUserId(actor.userId());
        campaign = campaignJpaRepository.save(campaign);

        List<WhatsAppBulkRecipient> recipients = new ArrayList<>();
        for (Lead lead : validLeads) {
            WhatsAppBulkRecipient recipient = new WhatsAppBulkRecipient();
            recipient.setTenantId(actor.tenantId());
            recipient.setCampaignId(campaign.getId());
            recipient.setLeadId(lead.getId());
            recipient.setPhone(lead.getPhone());
            recipient.setStatus(RecipientStatus.PENDING);
            recipients.add(recipient);
        }
        recipientJpaRepository.saveAll(recipients);

        bulkSendPublisher.publish(new BulkSendMessage(actor.tenantId(), campaign.getId()));

        auditService.record(AuditAction.CAMPAIGN_SENT, campaign.getId(),
                "Campanha \"" + campaign.getName() + "\" enfileirada para " + validLeads.size() + " destinatário(s)",
                null,
                java.util.Map.of("instanceId", instance.getId().toString(),
                        "totalRecipients", validLeads.size(),
                        "usedTemplate", request.templateId() != null));

        return toResponse(campaign);
    }

    private String resolveMessageContent(CreateBulkCampaignRequest request, AuthenticatedUser actor) {
        if (request.templateId() != null) {
            WhatsAppTemplate template = templateJpaRepository.findByIdAndTenantId(request.templateId(), actor.tenantId())
                    .orElseThrow(() -> new BusinessException("Template informado não pertence ao seu tenant"));
            return template.getContent();
        }
        if (request.messageContent() == null || request.messageContent().isBlank()) {
            throw new BusinessException("Informe um template ou o texto da mensagem");
        }
        return request.messageContent();
    }

    private WhatsAppBulkCampaign findOwned(UUID id, AuthenticatedUser actor) {
        return campaignJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Campanha não encontrada"));
    }

    private WhatsAppBulkCampaignResponse toResponse(WhatsAppBulkCampaign campaign) {
        EntityRef instance = instanceJpaRepository.findById(campaign.getInstanceId())
                .map(i -> new EntityRef(i.getId(), i.getName())).orElse(null);
        return new WhatsAppBulkCampaignResponse(
                campaign.getId(), campaign.getName(), instance, campaign.getMessageContent(), campaign.getStatus(),
                campaign.getTotalRecipients(), campaign.getSentCount(), campaign.getFailedCount(),
                campaign.getCreatedAt(), campaign.getCompletedAt());
    }

    private List<WhatsAppBulkRecipientResponse> toRecipientResponses(List<WhatsAppBulkRecipient> recipients) {
        Set<UUID> leadIds = recipients.stream().map(WhatsAppBulkRecipient::getLeadId).filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, String> leadNames = leadJpaRepository.findAllById(leadIds).stream().collect(Collectors.toMap(Lead::getId, Lead::getName));
        return recipients.stream().map(recipient -> new WhatsAppBulkRecipientResponse(
                recipient.getId(),
                recipient.getLeadId() == null ? null : new EntityRef(recipient.getLeadId(), leadNames.get(recipient.getLeadId())),
                recipient.getPhone(), recipient.getStatus(), recipient.getErrorMessage(), recipient.getSentAt())).toList();
    }
}
