package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.application.lead.EntityRef;
import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.lead.LeadActivity;
import com.crmimobiliario.domain.lead.LeadActivityType;
import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.domain.whatsapp.WhatsAppConversation;
import com.crmimobiliario.domain.whatsapp.WhatsAppInstance;
import com.crmimobiliario.domain.whatsapp.WhatsAppMessage;
import com.crmimobiliario.infrastructure.persistence.LeadActivityJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppConversationJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppInstanceJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppMessageJpaRepository;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WhatsAppConversationService {

    private final WhatsAppConversationJpaRepository conversationJpaRepository;
    private final WhatsAppMessageJpaRepository messageJpaRepository;
    private final WhatsAppInstanceJpaRepository instanceJpaRepository;
    private final LeadJpaRepository leadJpaRepository;
    private final LeadActivityJpaRepository leadActivityJpaRepository;
    private final UserJpaRepository userJpaRepository;
    private final WhatsAppOutboundMessageSender outboundMessageSender;

    @Transactional(readOnly = true)
    public List<WhatsAppConversationResponse> listConversations(AuthenticatedUser actor, UUID leadId) {
        List<WhatsAppConversation> conversations = leadId != null
                ? conversationJpaRepository.findAllByTenantIdAndLeadId(actor.tenantId(), leadId)
                : conversationJpaRepository.findAllByTenantIdOrderByLastMessageAtDesc(actor.tenantId());
        return toResponses(conversations);
    }

    @Transactional(readOnly = true)
    public WhatsAppConversationDetailResponse getConversation(UUID id, AuthenticatedUser actor) {
        WhatsAppConversation conversation = findOwned(id, actor);
        List<WhatsAppMessageResponse> messages = messageJpaRepository.findAllByConversationIdOrderByCreatedAtAsc(conversation.getId())
                .stream().map(this::toMessageResponse).toList();
        return new WhatsAppConversationDetailResponse(toResponses(List.of(conversation)).get(0), messages);
    }

    @Transactional
    public WhatsAppMessageResponse sendMessage(UUID conversationId, SendWhatsAppMessageRequest request, AuthenticatedUser actor) {
        WhatsAppConversation conversation = findOwned(conversationId, actor);
        WhatsAppInstance instance = instanceJpaRepository.findById(conversation.getInstanceId())
                .orElseThrow(() -> new ResourceNotFoundException("Instância de WhatsApp não encontrada"));

        WhatsAppMessage message = outboundMessageSender.send(instance, conversation, request.content(), actor.userId(), false);
        return toMessageResponse(message);
    }

    @Transactional
    public WhatsAppConversationResponse linkToLead(UUID conversationId, LinkConversationRequest request, AuthenticatedUser actor) {
        WhatsAppConversation conversation = findOwned(conversationId, actor);
        Lead lead = leadJpaRepository.findByIdAndTenantId(request.leadId(), actor.tenantId())
                .orElseThrow(() -> new BusinessException("Lead informado não pertence ao seu tenant"));

        conversation.setLeadId(lead.getId());
        conversation = conversationJpaRepository.save(conversation);

        LeadActivity activity = new LeadActivity();
        activity.setTenantId(lead.getTenantId());
        activity.setLeadId(lead.getId());
        activity.setType(LeadActivityType.WHATSAPP_CONVERSATION_STARTED);
        activity.setDescription("Conversa de WhatsApp vinculada (" + conversation.getContactPhone() + ")");
        activity.setActorUserId(actor.userId());
        leadActivityJpaRepository.save(activity);

        return toResponses(List.of(conversation)).get(0);
    }

    @Transactional
    public WhatsAppConversationResponse transferConversation(UUID conversationId, TransferConversationRequest request, AuthenticatedUser actor) {
        WhatsAppConversation conversation = findOwned(conversationId, actor);
        userJpaRepository.findByIdAndTenantId(request.userId(), actor.tenantId())
                .orElseThrow(() -> new BusinessException("Usuário informado não pertence ao seu tenant"));

        conversation.setResponsibleUserId(request.userId());
        conversation = conversationJpaRepository.save(conversation);
        return toResponses(List.of(conversation)).get(0);
    }

    /**
     * Corretor assume a conversa manualmente — marca {@code handedOffAt} para
     * que o agente de IA pare de responder automaticamente (ver
     * ConversationAgentProcessor), e reivindica o lead se ainda não tiver
     * responsável. Não passa pelo motor de distribuição: assunção manual é
     * uma decisão explícita do corretor, não automática.
     */
    @Transactional
    public WhatsAppConversationResponse assumeConversation(UUID conversationId, AuthenticatedUser actor) {
        WhatsAppConversation conversation = findOwned(conversationId, actor);
        conversation.setHandedOffAt(Instant.now());
        if (conversation.getResponsibleUserId() == null) {
            conversation.setResponsibleUserId(actor.userId());
        }
        conversation = conversationJpaRepository.save(conversation);

        if (conversation.getLeadId() != null) {
            leadJpaRepository.findById(conversation.getLeadId()).ifPresent(lead -> {
                if (lead.getResponsibleUserId() == null) {
                    lead.setResponsibleUserId(actor.userId());
                    leadJpaRepository.save(lead);

                    LeadActivity activity = new LeadActivity();
                    activity.setTenantId(lead.getTenantId());
                    activity.setLeadId(lead.getId());
                    activity.setType(LeadActivityType.TRANSFERRED);
                    activity.setDescription("Corretor assumiu a conversa manualmente");
                    activity.setActorUserId(actor.userId());
                    leadActivityJpaRepository.save(activity);
                }
            });
        }

        return toResponses(List.of(conversation)).get(0);
    }

    private WhatsAppConversation findOwned(UUID id, AuthenticatedUser actor) {
        return conversationJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Conversa não encontrada"));
    }

    private List<WhatsAppConversationResponse> toResponses(List<WhatsAppConversation> conversations) {
        Set<UUID> instanceIds = conversations.stream().map(WhatsAppConversation::getInstanceId).collect(Collectors.toSet());
        Set<UUID> leadIds = conversations.stream().map(WhatsAppConversation::getLeadId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<UUID> userIds = conversations.stream().map(WhatsAppConversation::getResponsibleUserId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<UUID, WhatsAppInstance> instances = instanceJpaRepository.findAllById(instanceIds).stream()
                .collect(Collectors.toMap(WhatsAppInstance::getId, instance -> instance));
        Map<UUID, String> leadNames = leadJpaRepository.findAllById(leadIds).stream()
                .collect(Collectors.toMap(Lead::getId, Lead::getName));
        Map<UUID, String> userNames = userJpaRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getName));

        return conversations.stream().map(conversation -> {
            WhatsAppInstance instanceEntity = instances.get(conversation.getInstanceId());
            EntityRef instance = new EntityRef(conversation.getInstanceId(), instanceEntity != null ? instanceEntity.getName() : null);
            EntityRef lead = conversation.getLeadId() == null ? null : new EntityRef(conversation.getLeadId(), leadNames.get(conversation.getLeadId()));
            EntityRef responsible = conversation.getResponsibleUserId() == null ? null
                    : new EntityRef(conversation.getResponsibleUserId(), userNames.get(conversation.getResponsibleUserId()));
            WhatsAppMessage lastMessage = messageJpaRepository.findFirstByConversationIdOrderByCreatedAtDesc(conversation.getId()).orElse(null);
            boolean aiActive = instanceEntity != null && instanceEntity.isAiAgentEnabled() && conversation.getHandedOffAt() == null;

            return new WhatsAppConversationResponse(
                    conversation.getId(), instance, conversation.getContactPhone(), conversation.getContactName(),
                    lead, responsible, lastMessage == null ? null : toMessageResponse(lastMessage),
                    conversation.getLastMessageAt(), conversation.getHandedOffAt(),
                    aiActive ? WhatsAppHandlingMode.AI : WhatsAppHandlingMode.HUMAN, conversation.getCreatedAt());
        }).toList();
    }

    private WhatsAppMessageResponse toMessageResponse(WhatsAppMessage message) {
        EntityRef sender = message.getSenderUserId() == null ? null
                : new EntityRef(message.getSenderUserId(), userJpaRepository.findById(message.getSenderUserId()).map(User::getName).orElse(null));
        return new WhatsAppMessageResponse(message.getId(), message.getDirection(), message.getContent(), message.getStatus(),
                message.getSentiment(), message.getUrgency(), message.isAiGenerated(), sender, message.getCreatedAt());
    }
}
