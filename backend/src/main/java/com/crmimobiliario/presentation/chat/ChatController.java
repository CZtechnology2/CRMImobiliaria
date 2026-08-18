package com.crmimobiliario.presentation.chat;

import com.crmimobiliario.application.chat.ChatConversationResponse;
import com.crmimobiliario.application.chat.ChatMessageResponse;
import com.crmimobiliario.application.chat.ChatService;
import com.crmimobiliario.application.chat.CreateConversationRequest;
import com.crmimobiliario.application.chat.SendMessageRequest;
import com.crmimobiliario.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/chat")
@RequiredArgsConstructor
@Tag(name = "Chat interno")
public class ChatController {

    private final ChatService chatService;

    @GetMapping("/conversations")
    @PreAuthorize("hasAuthority('CHAT_VIEW')")
    public List<ChatConversationResponse> listConversations(@AuthenticationPrincipal AuthenticatedUser actor) {
        return chatService.listConversations(actor);
    }

    @PostMapping("/conversations")
    @PreAuthorize("hasAuthority('CHAT_SEND')")
    public ResponseEntity<ChatConversationResponse> createConversation(
            @Valid @RequestBody CreateConversationRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatService.createConversation(request, actor));
    }

    @GetMapping("/conversations/{id}/messages")
    @PreAuthorize("hasAuthority('CHAT_VIEW')")
    public List<ChatMessageResponse> listMessages(
            @PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant after) {
        return chatService.listMessages(id, actor, after);
    }

    @PostMapping("/conversations/{id}/messages")
    @PreAuthorize("hasAuthority('CHAT_SEND')")
    public ResponseEntity<ChatMessageResponse> sendMessage(
            @PathVariable UUID id, @Valid @RequestBody SendMessageRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatService.sendMessage(id, request, actor));
    }

    @PostMapping("/conversations/{id}/read")
    @PreAuthorize("hasAuthority('CHAT_VIEW')")
    public ResponseEntity<Void> markRead(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        chatService.markRead(id, actor);
        return ResponseEntity.noContent().build();
    }
}
