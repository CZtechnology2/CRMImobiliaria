package com.crmimobiliario.presentation.whatsapp;

import com.crmimobiliario.application.ai.ConversationSummaryResponse;
import com.crmimobiliario.application.ai.WhatsAppAiService;
import com.crmimobiliario.application.whatsapp.LinkConversationRequest;
import com.crmimobiliario.application.whatsapp.SendWhatsAppMessageRequest;
import com.crmimobiliario.application.whatsapp.TransferConversationRequest;
import com.crmimobiliario.application.whatsapp.WhatsAppConversationDetailResponse;
import com.crmimobiliario.application.whatsapp.WhatsAppConversationResponse;
import com.crmimobiliario.application.whatsapp.WhatsAppConversationService;
import com.crmimobiliario.application.whatsapp.WhatsAppMessageResponse;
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

@RestController
@RequestMapping("/api/v1/whatsapp/conversations")
@RequiredArgsConstructor
@Tag(name = "WhatsApp")
public class WhatsAppConversationController {

    private final WhatsAppConversationService conversationService;
    private final WhatsAppAiService whatsAppAiService;

    @GetMapping
    @PreAuthorize("hasAuthority('WHATSAPP_VIEW')")
    public List<WhatsAppConversationResponse> list(
            @AuthenticationPrincipal AuthenticatedUser actor, @RequestParam(required = false) UUID leadId) {
        return conversationService.listConversations(actor, leadId);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('WHATSAPP_VIEW')")
    public WhatsAppConversationDetailResponse get(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return conversationService.getConversation(id, actor);
    }

    @PostMapping("/{id}/messages")
    @PreAuthorize("hasAuthority('WHATSAPP_SEND')")
    public ResponseEntity<WhatsAppMessageResponse> sendMessage(
            @PathVariable UUID id, @Valid @RequestBody SendWhatsAppMessageRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(conversationService.sendMessage(id, request, actor));
    }

    @PostMapping("/{id}/link-lead")
    @PreAuthorize("hasAuthority('WHATSAPP_SEND')")
    public WhatsAppConversationResponse linkToLead(
            @PathVariable UUID id, @Valid @RequestBody LinkConversationRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return conversationService.linkToLead(id, request, actor);
    }

    @PostMapping("/{id}/transfer")
    @PreAuthorize("hasAuthority('WHATSAPP_SEND')")
    public WhatsAppConversationResponse transfer(
            @PathVariable UUID id, @Valid @RequestBody TransferConversationRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return conversationService.transferConversation(id, request, actor);
    }

    @PostMapping("/{id}/assume")
    @PreAuthorize("hasAuthority('WHATSAPP_SEND')")
    public WhatsAppConversationResponse assume(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return conversationService.assumeConversation(id, actor);
    }

    @GetMapping("/{id}/ai/summary")
    @PreAuthorize("hasAuthority('WHATSAPP_VIEW')")
    public ConversationSummaryResponse summary(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return whatsAppAiService.summarize(id, actor);
    }
}
