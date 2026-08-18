package com.crmimobiliario.application.chat;

import com.crmimobiliario.application.lead.EntityRef;
import com.crmimobiliario.application.notification.NotificationService;
import com.crmimobiliario.domain.chat.ChatConversation;
import com.crmimobiliario.domain.chat.ChatConversationType;
import com.crmimobiliario.domain.chat.ChatMessage;
import com.crmimobiliario.domain.chat.ChatParticipant;
import com.crmimobiliario.domain.notification.NotificationType;
import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.infrastructure.persistence.ChatConversationJpaRepository;
import com.crmimobiliario.infrastructure.persistence.ChatMessageJpaRepository;
import com.crmimobiliario.infrastructure.persistence.ChatParticipantJpaRepository;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import com.crmimobiliario.realtime.RealtimeEventPublisher;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatService {

    private static final Instant EPOCH = Instant.EPOCH;

    private final ChatConversationJpaRepository conversationJpaRepository;
    private final ChatParticipantJpaRepository participantJpaRepository;
    private final ChatMessageJpaRepository messageJpaRepository;
    private final UserJpaRepository userJpaRepository;
    private final NotificationService notificationService;
    private final RealtimeEventPublisher realtimeEventPublisher;

    @Transactional(readOnly = true)
    public List<ChatConversationResponse> listConversations(AuthenticatedUser actor) {
        List<ChatParticipant> memberships = participantJpaRepository.findAllByUserId(actor.userId());
        return memberships.stream()
                .map(membership -> conversationJpaRepository.findById(membership.getConversationId())
                        .map(conversation -> toResponse(conversation, membership))
                        .orElse(null))
                .filter(java.util.Objects::nonNull)
                .sorted(Comparator.comparing(
                        (ChatConversationResponse c) -> c.lastMessage() != null ? c.lastMessage().createdAt() : c.createdAt())
                        .reversed())
                .toList();
    }

    @Transactional
    public ChatConversationResponse createConversation(CreateConversationRequest request, AuthenticatedUser actor) {
        Set<UUID> memberIds = new LinkedHashSet<>(request.participantUserIds());
        memberIds.add(actor.userId());
        memberIds.remove(null);
        if (memberIds.size() < 2) {
            throw new BusinessException("Selecione pelo menos um outro participante");
        }

        Map<UUID, User> members = userJpaRepository.findAllById(memberIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));
        for (UUID id : memberIds) {
            if (!members.containsKey(id) || !actor.tenantId().equals(members.get(id).getTenantId())) {
                throw new BusinessException("Participante informado não pertence ao seu tenant");
            }
        }

        ChatConversationType type = memberIds.size() == 2 && request.name() == null ? ChatConversationType.DIRECT : ChatConversationType.GROUP;

        if (type == ChatConversationType.DIRECT) {
            UUID otherId = memberIds.stream().filter(id -> !id.equals(actor.userId())).findFirst().orElseThrow();
            var existing = findExistingDirectConversation(actor.userId(), otherId);
            if (existing.isPresent()) {
                ChatParticipant membership = participantJpaRepository
                        .findByConversationIdAndUserId(existing.get().getId(), actor.userId()).orElseThrow();
                return toResponse(existing.get(), membership);
            }
        }

        ChatConversation conversation = new ChatConversation();
        conversation.setTenantId(actor.tenantId());
        conversation.setType(type);
        conversation.setName(request.name());
        conversation.setCreatedByUserId(actor.userId());
        conversation = conversationJpaRepository.save(conversation);

        ChatParticipant ownMembership = null;
        for (UUID memberId : memberIds) {
            ChatParticipant participant = new ChatParticipant();
            participant.setTenantId(actor.tenantId());
            participant.setConversationId(conversation.getId());
            participant.setUserId(memberId);
            if (memberId.equals(actor.userId())) {
                participant.setLastReadAt(Instant.now());
            }
            participant = participantJpaRepository.save(participant);
            if (memberId.equals(actor.userId())) {
                ownMembership = participant;
            }
        }

        return toResponse(conversation, ownMembership);
    }

    @Transactional
    public ChatMessageResponse sendMessage(UUID conversationId, SendMessageRequest request, AuthenticatedUser actor) {
        requireParticipant(conversationId, actor);

        ChatMessage message = new ChatMessage();
        message.setTenantId(actor.tenantId());
        message.setConversationId(conversationId);
        message.setSenderUserId(actor.userId());
        message.setContent(request.content());
        message = messageJpaRepository.save(message);

        ChatParticipant membership = participantJpaRepository.findByConversationIdAndUserId(conversationId, actor.userId()).orElseThrow();
        membership.setLastReadAt(message.getCreatedAt());
        participantJpaRepository.save(membership);

        ChatMessageResponse response = toResponse(message, Map.of(actor.userId(), actor.name()));
        notifyOtherParticipants(conversationId, actor, response);
        return response;
    }

    private void notifyOtherParticipants(UUID conversationId, AuthenticatedUser sender, ChatMessageResponse messageResponse) {
        List<ChatParticipant> members = participantJpaRepository.findAllByConversationId(conversationId);
        for (ChatParticipant member : members) {
            if (member.getUserId().equals(sender.userId())) {
                continue;
            }
            realtimeEventPublisher.notifyUser(member.getUserId(), "/queue/chat", messageResponse);
            notificationService.create(sender.tenantId(), member.getUserId(), NotificationType.CHAT_MESSAGE_RECEIVED,
                    "Nova mensagem de " + sender.name(), messageResponse.content(), null, null);
        }
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse> listMessages(UUID conversationId, AuthenticatedUser actor, Instant after) {
        requireParticipant(conversationId, actor);
        List<ChatMessage> messages = after != null
                ? messageJpaRepository.findAllByConversationIdAndCreatedAtAfterOrderByCreatedAtAsc(conversationId, after)
                : messageJpaRepository.findAllByConversationIdOrderByCreatedAtAsc(conversationId);

        Map<UUID, String> senderNames = userJpaRepository.findAllById(
                messages.stream().map(ChatMessage::getSenderUserId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(User::getId, User::getName));

        return messages.stream().map(m -> toResponse(m, senderNames)).toList();
    }

    @Transactional
    public void markRead(UUID conversationId, AuthenticatedUser actor) {
        ChatParticipant membership = requireParticipant(conversationId, actor);
        membership.setLastReadAt(Instant.now());
        participantJpaRepository.save(membership);
    }

    private ChatParticipant requireParticipant(UUID conversationId, AuthenticatedUser actor) {
        conversationJpaRepository.findByIdAndTenantId(conversationId, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Conversa não encontrada"));
        return participantJpaRepository.findByConversationIdAndUserId(conversationId, actor.userId())
                .orElseThrow(() -> new BusinessException("Você não participa desta conversa"));
    }

    private java.util.Optional<ChatConversation> findExistingDirectConversation(UUID userA, UUID userB) {
        List<ChatParticipant> myMemberships = participantJpaRepository.findAllByUserId(userA);
        for (ChatParticipant membership : myMemberships) {
            ChatConversation conversation = conversationJpaRepository.findById(membership.getConversationId()).orElse(null);
            if (conversation == null || conversation.getType() != ChatConversationType.DIRECT) {
                continue;
            }
            List<ChatParticipant> members = participantJpaRepository.findAllByConversationId(conversation.getId());
            boolean matches = members.size() == 2 && members.stream().anyMatch(m -> m.getUserId().equals(userB));
            if (matches) {
                return java.util.Optional.of(conversation);
            }
        }
        return java.util.Optional.empty();
    }

    private ChatConversationResponse toResponse(ChatConversation conversation, ChatParticipant ownMembership) {
        List<ChatParticipant> members = participantJpaRepository.findAllByConversationId(conversation.getId());
        Map<UUID, String> names = userJpaRepository.findAllById(
                members.stream().map(ChatParticipant::getUserId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(User::getId, User::getName));

        List<EntityRef> participants = members.stream()
                .map(m -> new EntityRef(m.getUserId(), names.get(m.getUserId())))
                .toList();

        ChatMessage lastMessage = messageJpaRepository.findFirstByConversationIdOrderByCreatedAtDesc(conversation.getId()).orElse(null);
        ChatMessageResponse lastMessageResponse = lastMessage == null ? null
                : toResponse(lastMessage, Map.of(lastMessage.getSenderUserId(), names.getOrDefault(lastMessage.getSenderUserId(), "")));

        Instant since = ownMembership != null && ownMembership.getLastReadAt() != null ? ownMembership.getLastReadAt() : EPOCH;
        long unread = messageJpaRepository.countByConversationIdAndCreatedAtAfter(conversation.getId(), since);

        return new ChatConversationResponse(
                conversation.getId(), conversation.getType(), conversation.getName(),
                participants, lastMessageResponse, unread, conversation.getCreatedAt());
    }

    private ChatMessageResponse toResponse(ChatMessage message, Map<UUID, String> senderNames) {
        EntityRef sender = new EntityRef(message.getSenderUserId(), senderNames.get(message.getSenderUserId()));
        return new ChatMessageResponse(message.getId(), message.getConversationId(), sender, message.getContent(), message.getCreatedAt());
    }
}
