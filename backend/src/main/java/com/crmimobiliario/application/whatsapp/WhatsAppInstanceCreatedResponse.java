package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.domain.conversation.ChannelInstanceStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Mesmo formato de {@link WhatsAppInstanceResponse}, só que com
 * {@code webhookSecret} a mais — devolvido exclusivamente pelo endpoint de
 * criação (ver {@code WhatsAppInstanceController#connect}), nunca por
 * {@code list}/{@code get}/qualquer outro. É o mesmo valor de
 * {@code channel_instances.webhook_token} (o segredo de 32 bytes aleatórios
 * já usado para autenticar o webhook — ver {@code WhatsAppWebhookService}),
 * exposto aqui só para o registro do admin no momento da criação; depois
 * disso não há como recuperá-lo de novo pela API.
 */
public record WhatsAppInstanceCreatedResponse(
        UUID id,
        String name,
        String phoneNumber,
        ChannelInstanceStatus status,
        String qrCodeBase64,
        String phonePairingCode,
        boolean aiAgentEnabled,
        Instant lastConnectedAt,
        Instant createdAt,
        String webhookSecret) {
}
