package com.crmimobiliario.presentation.meta;

import com.crmimobiliario.application.meta.MetaWebhookService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint público único para todos os eventos da Meta (Instagram + Messenger
 * inscritos no mesmo App) — sem token por instância na URL (diferente do
 * WhatsApp), protegido pelo handshake de verificação (GET) e pela assinatura
 * {@code X-Hub-Signature-256} (POST). Ver {@code SecurityConfig} para a
 * liberação deste caminho e {@code MetaWebhookService} para a resolução do
 * tenant a partir do payload.
 */
@RestController
@RequestMapping("/api/v1/webhooks/meta")
@RequiredArgsConstructor
@Tag(name = "Meta")
public class MetaWebhookController {

    private final MetaWebhookService webhookService;

    @Value("${app.meta.webhook-verify-token}")
    private String webhookVerifyToken;

    @GetMapping
    public ResponseEntity<String> verify(
            @RequestParam("hub.mode") String mode,
            @RequestParam("hub.verify_token") String verifyToken,
            @RequestParam("hub.challenge") String challenge) {
        if ("subscribe".equals(mode) && webhookVerifyToken.equals(verifyToken)) {
            return ResponseEntity.ok(challenge);
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    @PostMapping
    public ResponseEntity<Void> receive(
            @RequestHeader(value = "X-Hub-Signature-256", required = false) String signature,
            @RequestBody String rawBody) {
        webhookService.handleEvent(rawBody, signature);
        return ResponseEntity.ok().build();
    }
}
