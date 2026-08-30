package com.crmimobiliario.application.conversation;

import com.crmimobiliario.application.lead.EntityRef;
import com.crmimobiliario.domain.conversation.ChannelInstance;
import com.crmimobiliario.domain.conversation.Conversation;
import com.crmimobiliario.domain.conversation.ConversationMessage;
import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.lead.LeadActivity;
import com.crmimobiliario.domain.lead.LeadActivityType;
import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.infrastructure.persistence.ChannelInstanceJpaRepository;
import com.crmimobiliario.infrastructure.persistence.ConversationJpaRepository;
import com.crmimobiliario.infrastructure.persistence.ConversationMessageJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadActivityJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import com.crmimobiliario.application.whatsapp.WhatsAppOptOutGuard;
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
public class ConversationService {

    private final ConversationJpaRepository conversationJpaRepository;
    private final ConversationMessageJpaRepository messageJpaRepository;
    private final ChannelInstanceJpaRepository instanceJpaRepository;
    private final LeadJpaRepository leadJpaRepository;
    private final LeadActivityJpaRepository leadActivityJpaRepository;
    private final UserJpaRepository userJpaRepository;
    private final ConversationOutboundSender outboundMessageSender;
    private final WhatsAppOptOutGuard optOutGuard;

    @Transactional(readOnly = true)
    public List<ConversationResponse> listConversations(AuthenticatedUser actor, UUID leadId) {
        List<Conversation> conversations = leadId != null
                ? conversationJpaRepository.findAllByTenantIdAndLeadId(actor.tenantId(), leadId)
                : conversationJpaRepository.findAllByTenantIdOrderByLastMessageAtDesc(actor.tenantId());
        return toResponses(conversations);
    }

    @Transactional(readOnly = true)
    public ConversationDetailResponse getConversation(UUID id, AuthenticatedUser actor) {
        Conversation conversation = findOwned(id, actor);
        List<MessageResponse> messages = messageJpaRepository.findAllByConversationIdOrderByCreatedAtAsc(conversation.getId())
                .stream().map(this::toMessageResponse).toList();
        return new ConversationDetailResponse(toResponses(List.of(conversation)).get(0), messages);
    }

    /**
     * Envio manual 1:1 do corretor — único caminho onde a guarda de opt-out
     * admite exceção explícita (spec do usuário: "mensagem 1:1 iniciada por
     * corretor humano pode ter override explícito com registro no audit
     * log"). {@code WppConnectOutboundSender}/{@code MetaOutboundSender} não
     * checam a guarda de novo quando {@code senderUserId != null} — a decisão
     * é tomada aqui, antes de chamar o sender.
     */
    @Transactional
    public MessageResponse sendMessage(UUID conversationId, SendMessageRequest request, AuthenticatedUser actor) {
        Conversation conversation = findOwned(conversationId, actor);
        ChannelInstance instance = instanceJpaRepository.findById(conversation.getInstanceId())
                .orElseThrow(() -> new ResourceNotFoundException("Instância não encontrada"));

        if (optOutGuard.isOptedOut(actor.tenantId(), conversation.getContactIdentifier())) {
            if (!request.override()) {
                throw new BusinessException("Contato descadastrado (opt-out) — envio bloqueado. Use a opção de override para forçar o envio.");
            }
            if (conversation.getLeadId() != null) {
                LeadActivity activity = new LeadActivity();
                activity.setTenantId(actor.tenantId());
                activity.setLeadId(conversation.getLeadId());
                activity.setType(LeadActivityType.OPT_OUT_OVERRIDE);
                activity.setDescription("Corretor forçou envio para contato descadastrado (" + conversation.getContactIdentifier() + ")");
                activity.setActorUserId(actor.userId());
                leadActivityJpaRepository.save(activity);
            }
        }

        ConversationMessage message = outboundMessageSender.send(instance, conversation, request.content(), actor.userId(), false);
        return toMessageResponse(message);
    }

    @Transactional
    public ConversationResponse linkToLead(UUID conversationId, LinkConversationRequest request, AuthenticatedUser actor) {
        Conversation conversation = findOwned(conversationId, actor);
        Lead lead = leadJpaRepository.findByIdAndTenantId(request.leadId(), actor.tenantId())
                .orElseThrow(() -> new BusinessException("Lead informado não pertence ao seu tenant"));

        conversation.setLeadId(lead.getId());
        conversation = conversationJpaRepository.save(conversation);

        LeadActivity activity = new LeadActivity();
        activity.setTenantId(lead.getTenantId());
        activity.setLeadId(lead.getId());
        activity.setType(LeadActivityType.WHATSAPP_CONVERSATION_STARTED);
        activity.setDescription("Conversa vinculada (" + conversation.getContactIdentifier() + ")");
        activity.setActorUserId(actor.userId());
        leadActivityJpaRepository.save(activity);

        return toResponses(List.of(conversation)).get(0);
    }

    @Transactional
    public ConversationResponse transferConversation(UUID conversationId, TransferConversationRequest request, AuthenticatedUser actor) {
        Conversation conversation = findOwned(conversationId, actor);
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
    public ConversationResponse assumeConversation(UUID conversationId, AuthenticatedUser actor) {
        Conversation conversation = findOwned(conversationId, actor);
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

    private Conversation findOwned(UUID id, AuthenticatedUser actor) {
        return conversationJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Conversa não encontrada"));
    }

    private List<ConversationResponse> toResponses(List<Conversation> conversations) {
        Set<UUID> instanceIds = conversations.stream().map(Conversation::getInstanceId).collect(Collectors.toSet());
        Set<UUID> leadIds = conversations.stream().map(Conversation::getLeadId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<UUID> userIds = conversations.stream().map(Conversation::getResponsibleUserId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<UUID, ChannelInstance> instances = instanceJpaRepository.findAllById(instanceIds).stream()
                .collect(Collectors.toMap(ChannelInstance::getId, instance -> instance));
        Map<UUID, String> leadNames = leadJpaRepository.findAllById(leadIds).stream()
                .collect(Collectors.toMap(Lead::getId, Lead::getName));
        Map<UUID, String> userNames = userJpaRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getName));

        return conversations.stream().map(conversation -> {
            ChannelInstance instanceEntity = instances.get(conversation.getInstanceId());
            EntityRef instance = new EntityRef(conversation.getInstanceId(), instanceEntity != null ? instanceEntity.getName() : null);
            EntityRef lead = conversation.getLeadId() == null ? null : new EntityRef(conversation.getLeadId(), leadNames.get(conversation.getLeadId()));
            EntityRef responsible = conversation.getResponsibleUserId() == null ? null
                    : new EntityRef(conversation.getResponsibleUserId(), userNames.get(conversation.getResponsibleUserId()));
            ConversationMessage lastMessage = messageJpaRepository.findFirstByConversationIdOrderByCreatedAtDesc(conversation.getId()).orElse(null);
            boolean aiActive = instanceEntity != null && instanceEntity.isAiAgentEnabled() && conversation.getHandedOffAt() == null;

            return new ConversationResponse(
                    conversation.getId(), conversation.getChannel(), instance, conversation.getContactIdentifier(), conversation.getContactName(),
                    lead, responsible, lastMessage == null ? null : toMessageResponse(lastMessage),
                    conversation.getLastMessageAt(), conversation.getHandedOffAt(),
                    aiActive ? HandlingMode.AI : HandlingMode.HUMAN, conversation.getCreatedAt());
        }).toList();
    }

    private MessageResponse toMessageResponse(ConversationMessage message) {
        EntityRef sender = message.getSenderUserId() == null ? null
                : new EntityRef(message.getSenderUserId(), userJpaRepository.findById(message.getSenderUserId()).map(User::getName).orElse(null));
        return new MessageResponse(message.getId(), message.getDirection(), message.getContent(), message.getStatus(),
                message.getSentiment(), message.getUrgency(), message.isAiGenerated(), sender, message.getCreatedAt());
    }
}
