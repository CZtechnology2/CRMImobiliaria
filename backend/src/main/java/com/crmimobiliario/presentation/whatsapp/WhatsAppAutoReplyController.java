package com.crmimobiliario.presentation.whatsapp;

import com.crmimobiliario.application.whatsapp.WhatsAppAutoReplyRuleRequest;
import com.crmimobiliario.application.whatsapp.WhatsAppAutoReplyRuleResponse;
import com.crmimobiliario.application.whatsapp.WhatsAppAutoReplyService;
import com.crmimobiliario.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/whatsapp/auto-reply-rules")
@RequiredArgsConstructor
@Tag(name = "WhatsApp")
public class WhatsAppAutoReplyController {

    private final WhatsAppAutoReplyService autoReplyService;

    @GetMapping
    @PreAuthorize("hasAuthority('WHATSAPP_VIEW')")
    public List<WhatsAppAutoReplyRuleResponse> list(@AuthenticationPrincipal AuthenticatedUser actor) {
        return autoReplyService.listRules(actor);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('WHATSAPP_MANAGE')")
    public ResponseEntity<WhatsAppAutoReplyRuleResponse> create(
            @Valid @RequestBody WhatsAppAutoReplyRuleRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(autoReplyService.createRule(request, actor));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('WHATSAPP_MANAGE')")
    public WhatsAppAutoReplyRuleResponse update(
            @PathVariable UUID id, @Valid @RequestBody WhatsAppAutoReplyRuleRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return autoReplyService.updateRule(id, request, actor);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('WHATSAPP_MANAGE')")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        autoReplyService.deleteRule(id, actor);
        return ResponseEntity.noContent().build();
    }
}
