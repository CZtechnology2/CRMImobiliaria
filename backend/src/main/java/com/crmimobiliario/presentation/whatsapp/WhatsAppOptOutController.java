package com.crmimobiliario.presentation.whatsapp;

import com.crmimobiliario.application.whatsapp.RegisterOptOutRequest;
import com.crmimobiliario.application.whatsapp.WhatsAppOptOutGuard;
import com.crmimobiliario.application.whatsapp.WhatsAppOptOutResponse;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Descadastros de WhatsApp (opt-out) — ver {@link WhatsAppOptOutGuard}. */
@RestController
@RequestMapping("/api/v1/whatsapp/opt-outs")
@RequiredArgsConstructor
@Tag(name = "WhatsApp")
public class WhatsAppOptOutController {

    private final WhatsAppOptOutGuard optOutGuard;

    @GetMapping
    @PreAuthorize("hasAuthority('WHATSAPP_VIEW')")
    public List<WhatsAppOptOutResponse> list(
            @AuthenticationPrincipal AuthenticatedUser actor, @RequestParam(required = false) String phone) {
        return optOutGuard.list(actor.tenantId(), phone);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('WHATSAPP_MANAGE')")
    public ResponseEntity<WhatsAppOptOutResponse> register(
            @Valid @RequestBody RegisterOptOutRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(optOutGuard.registerManually(actor.tenantId(), request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('WHATSAPP_MANAGE')")
    public ResponseEntity<Void> remove(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        optOutGuard.remove(id, actor.tenantId());
        return ResponseEntity.noContent().build();
    }
}
