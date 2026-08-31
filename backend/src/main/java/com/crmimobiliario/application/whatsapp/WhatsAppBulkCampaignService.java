package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.application.lead.EntityRef;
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
import com.crmimobiliario.infrastructure.ratelimit.RateLimitResult;
import com.crmimobiliario.infrastructure.ratelimit.RateLimiterService;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.RateLimitExceededException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Cria campanhas de disparo em massa e devolve na hora (o envio de fato
 * acontece de forma assíncrona pela fila, um destinatário por vez com atraso
 * entre cada envio — ver WhatsAppBulkSendListener/Processor). O atraso
 * configurável entre envios já ajuda contra banimento, mas não limita o
 * volume total do dia — daí o teto diário de destinatários por tenant logo
 * abaixo (rate limit de "volume", não de "requisição": consome a cota pela
 * quantidade de destinatários da campanha, não 1 por chamada — ver
 * {@link RateLimiterService#tryConsume(String, int, int, Duration)}).
 */
@Service
@RequiredArgsConstructor
public class WhatsAppBulkCampaignService {

    private final WhatsAppBulkCampaignJpaRepository campaignJpaRepository;
    private final WhatsAppBulkRecipientJpaRepository recipientJpaRepository;
    private final ChannelInstanceJpaRepository instanceJpaRepository;
    private final WhatsAppTemplateJpaRepository templateJpaRepository;
    private final LeadJpaRepository leadJpaRepository;
    private final WhatsAppBulkSendPublisher bulkSendPublisher;
    private final RateLimiterService rateLimiterService;

    @Value("${app.rate-limit.whatsapp-bulk-send.max-recipients-per-day:500}")
    private int maxBulkRecipientsPerDay;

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

        RateLimitResult dailyQuota = rateLimiterService.tryConsume(
                "whatsapp-bulk-send:" + actor.tenantId(), validLeads.size(), maxBulkRecipientsPerDay, Duration.ofDays(1));
        if (!dailyQuota.allowed()) {
            throw new RateLimitExceededException(
                    "Limite diário de destinatários de disparo em massa atingido para este tenant (máx. "
                            + maxBulkRecipientsPerDay + "/dia). Tente novamente mais tarde ou amanhã.",
                    dailyQuota.retryAfterSeconds(), "whatsapp-bulk-send");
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
