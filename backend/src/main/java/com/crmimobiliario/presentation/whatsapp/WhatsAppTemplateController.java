package com.crmimobiliario.presentation.whatsapp;

import com.crmimobiliario.application.whatsapp.WhatsAppTemplateRequest;
import com.crmimobiliario.application.whatsapp.WhatsAppTemplateResponse;
import com.crmimobiliario.application.whatsapp.WhatsAppTemplateService;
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
@RequestMapping("/api/v1/whatsapp/templates")
@RequiredArgsConstructor
@Tag(name = "WhatsApp")
public class WhatsAppTemplateController {

    private final WhatsAppTemplateService templateService;

    @GetMapping
    @PreAuthorize("hasAuthority('WHATSAPP_VIEW')")
    public List<WhatsAppTemplateResponse> list(@AuthenticationPrincipal AuthenticatedUser actor) {
        return templateService.listTemplates(actor);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('WHATSAPP_MANAGE')")
    public ResponseEntity<WhatsAppTemplateResponse> create(
            @Valid @RequestBody WhatsAppTemplateRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(templateService.createTemplate(request, actor));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('WHATSAPP_MANAGE')")
    public WhatsAppTemplateResponse update(
            @PathVariable UUID id, @Valid @RequestBody WhatsAppTemplateRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return templateService.updateTemplate(id, request, actor);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('WHATSAPP_MANAGE')")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        templateService.deleteTemplate(id, actor);
        return ResponseEntity.noContent().build();
    }
}
