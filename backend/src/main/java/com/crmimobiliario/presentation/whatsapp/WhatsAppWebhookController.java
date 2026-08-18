package com.crmimobiliario.presentation.whatsapp;

import com.crmimobiliario.application.whatsapp.WhatsAppWebhookService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** Endpoint público que o WPPConnect chama a cada evento — sem JWT, protegido pelo token na URL (ver SecurityConfig). */
@RestController
@RequestMapping("/api/v1/webhooks/whatsapp")
@RequiredArgsConstructor
@Tag(name = "WhatsApp")
public class WhatsAppWebhookController {

    private final WhatsAppWebhookService webhookService;

    @PostMapping("/{webhookToken}")
    public ResponseEntity<Void> receive(@PathVariable String webhookToken, @RequestBody JsonNode payload) {
        webhookService.handleWebhook(webhookToken, payload);
        return ResponseEntity.ok().build();
    }
}
