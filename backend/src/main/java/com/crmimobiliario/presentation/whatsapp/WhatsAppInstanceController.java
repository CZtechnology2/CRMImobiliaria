package com.crmimobiliario.presentation.whatsapp;

import com.crmimobiliario.application.whatsapp.ConnectInstanceRequest;
import com.crmimobiliario.application.whatsapp.SetAiAgentEnabledRequest;
import com.crmimobiliario.application.whatsapp.WhatsAppInstanceCreatedResponse;
import com.crmimobiliario.application.whatsapp.WhatsAppInstanceResponse;
import com.crmimobiliario.application.whatsapp.WhatsAppInstanceService;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/whatsapp/instances")
@RequiredArgsConstructor
@Tag(name = "WhatsApp")
public class WhatsAppInstanceController {

    private final WhatsAppInstanceService instanceService;

    @GetMapping
    @PreAuthorize("hasAuthority('WHATSAPP_VIEW')")
    public List<WhatsAppInstanceResponse> list(@AuthenticationPrincipal AuthenticatedUser actor) {
        return instanceService.listInstances(actor);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('WHATSAPP_MANAGE')")
    public ResponseEntity<WhatsAppInstanceCreatedResponse> connect(
            @Valid @RequestBody ConnectInstanceRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(instanceService.connectInstance(request, actor));
    }

    @PostMapping("/{id}/refresh-qr")
    @PreAuthorize("hasAuthority('WHATSAPP_MANAGE')")
    public WhatsAppInstanceResponse refreshQrCode(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return instanceService.refreshQrCode(id, actor);
    }

    @PostMapping("/{id}/sync-status")
    @PreAuthorize("hasAuthority('WHATSAPP_VIEW')")
    public WhatsAppInstanceResponse syncStatus(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return instanceService.syncStatus(id, actor);
    }

    @PatchMapping("/{id}/ai-agent")
    @PreAuthorize("hasAuthority('WHATSAPP_MANAGE')")
    public WhatsAppInstanceResponse setAiAgentEnabled(
            @PathVariable UUID id, @Valid @RequestBody SetAiAgentEnabledRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return instanceService.setAiAgentEnabled(id, request.enabled(), actor);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('WHATSAPP_MANAGE')")
    public ResponseEntity<Void> disconnect(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        instanceService.disconnectInstance(id, actor);
        return ResponseEntity.noContent().build();
    }
}
