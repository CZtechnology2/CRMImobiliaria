package com.crmimobiliario.security;

import java.security.Principal;
import java.util.UUID;

/**
 * Principal resolvido a partir do JWT em cada requisição autenticada.
 * Injetável em controllers via {@code @AuthenticationPrincipal}. Implementa
 * {@link Principal} com {@code getName() == userId.toString()} porque o STOMP
 * de tempo real (Fase 8) depende disso: {@code SimpMessagingTemplate.convertAndSendToUser}
 * roteia a mensagem comparando o destino contra {@code Authentication.getName()}
 * da sessão conectada — sem esse método, cairia no {@code toString()} do
 * record e a entrega privada nunca encontraria a sessão certa.
 */
public record AuthenticatedUser(UUID userId, UUID tenantId, String role, String email, String name) implements Principal {

    @Override
    public String getName() {
        return userId.toString();
    }
}
