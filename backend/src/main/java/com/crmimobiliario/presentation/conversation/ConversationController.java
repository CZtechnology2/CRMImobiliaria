package com.crmimobiliario.presentation.conversation;

import com.crmimobiliario.application.ai.ConversationSummaryResponse;
import com.crmimobiliario.application.conversation.ConversationAiService;
import com.crmimobiliario.application.conversation.ConversationDetailResponse;
import com.crmimobiliario.application.conversation.ConversationResponse;
import com.crmimobiliario.application.conversation.ConversationService;
import com.crmimobiliario.application.conversation.LinkConversationRequest;
import com.crmimobiliario.application.conversation.MessageResponse;
import com.crmimobiliario.application.conversation.SendMessageRequest;
import com.crmimobiliario.application.conversation.TransferConversationRequest;
import com.crmimobiliario.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Caixa de entrada unificada de conversas (WhatsApp hoje; Instagram/Messenger em fases futuras — ver plano de omnichannel). */
@RestController
@RequestMapping("/api/v1/conversations")
@RequiredArgsConstructor
@Tag(name = "Conversas")
public class ConversationController {

    private final ConversationService conversationService;
    private final ConversationAiService conversationAiService;

    @GetMapping
    @PreAuthorize("hasAuthority('WHATSAPP_VIEW')")
    public List<ConversationResponse> list(
            @AuthenticationPrincipal AuthenticatedUser actor, @RequestParam(required = false) UUID leadId) {
        return conversationService.listConversations(actor, leadId);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('WHATSAPP_VIEW')")
    public ConversationDetailResponse get(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return conversationService.getConversation(id, actor);
    }

    @PostMapping("/{id}/messages")
    @PreAuthorize("hasAuthority('WHATSAPP_SEND')")
    public ResponseEntity<MessageResponse> sendMessage(
            @PathVariable UUID id, @Valid @RequestBody SendMessageRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(conversationService.sendMessage(id, request, actor));
    }

    @PostMapping("/{id}/link-lead")
    @PreAuthorize("hasAuthority('WHATSAPP_SEND')")
    public ConversationResponse linkToLead(
            @PathVariable UUID id, @Valid @RequestBody LinkConversationRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return conversationService.linkToLead(id, request, actor);
    }

    @PostMapping("/{id}/transfer")
    @PreAuthorize("hasAuthority('WHATSAPP_SEND')")
    public ConversationResponse transfer(
            @PathVariable UUID id, @Valid @RequestBody TransferConversationRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return conversationService.transferConversation(id, request, actor);
    }

    @PostMapping("/{id}/assume")
    @PreAuthorize("hasAuthority('WHATSAPP_SEND')")
    public ConversationResponse assume(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return conversationService.assumeConversation(id, actor);
    }

    @GetMapping("/{id}/ai/summary")
    @PreAuthorize("hasAuthority('WHATSAPP_VIEW')")
    public ConversationSummaryResponse summary(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return conversationAiService.summarize(id, actor);
    }
}
